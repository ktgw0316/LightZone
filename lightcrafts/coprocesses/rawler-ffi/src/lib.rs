use image::DynamicImage;
use rawler::{
    RawImageData,
    decoders::{Decoder, RawDecodeParams},
    imgop::{
        color::OutputSpace,
        render::{ProcessingStep, RenderOptions, StepSet, render, render_linear_raw},
    },
    rawsource::RawSource,
};
use serde_json::json;
use std::{
    cell::RefCell,
    ffi::{CStr, CString, c_char, c_int},
    panic::{AssertUnwindSafe, catch_unwind},
    path::Path,
    ptr,
    time::UNIX_EPOCH,
};

const IMAGE_PREVIEW: c_int = 0;
const IMAGE_THUMBNAIL: c_int = 1;
const IMAGE_DEVELOPED: c_int = 2;

pub struct RawSession {
    source: RawSource,
    decoder: Box<dyn Decoder>,
    params: RawDecodeParams,
    description: CString,
    make: String,
    model: String,
    raw_width: usize,
    raw_height: usize,
    width: usize,
    height: usize,
    channels: usize,
    filters: i32,
    raw_colors: usize,
    cfa_pattern: String,
    cfa_width: usize,
    cfa_height: usize,
    bits_per_sample: usize,
    black_level_pattern: Vec<f32>,
    black_level_width: usize,
    black_level_height: usize,
    white_levels: Vec<u32>,
    active_area: Option<[usize; 4]>,
    iso: u32,
    shutter: f32,
    aperture: f32,
    focal_length: f32,
    timestamp: i64,
    camera_multipliers: [f32; 4],
    thumbnail_width: usize,
    thumbnail_height: usize,
}

#[repr(C)]
#[derive(Default)]
pub struct OwnedImage {
    data: *mut u8,
    len: usize,
    width: u32,
    height: u32,
    channels: u32,
}

#[repr(C)]
#[derive(Default)]
pub struct OwnedBayer {
    data: *mut u16,
    len: usize,
    width: u32,
    height: u32,
    bits_per_sample: u32,
}

#[repr(C)]
#[derive(Default)]
pub struct OwnedRgb16 {
    data: *mut u16,
    len: usize,
    width: u32,
    height: u32,
    channels: u32,
}

thread_local! {
    static LAST_ERROR: RefCell<CString> = RefCell::new(CString::default());
}

fn set_error(message: impl AsRef<str>) {
    let message = message.as_ref().replace('\0', " ");
    let message = CString::new(message).unwrap_or_default();
    LAST_ERROR.with(|error| *error.borrow_mut() = message);
}

fn ratio(value: Option<rawler::formats::tiff::Rational>) -> f32 {
    value
        .filter(|value| value.d != 0)
        .map_or(0.0, |value| value.n as f32 / value.d as f32)
}

fn recognized_bayer(pattern: &str) -> i32 {
    match pattern {
        "BGGR" => 0x16161616,
        "GRBG" => 0x61616161,
        "GBRG" => 0x49494949,
        "RGGB" => 0x94949494u32 as i32,
        _ => -1,
    }
}

fn image_dimensions(image: Option<DynamicImage>) -> (usize, usize) {
    image.map_or((0, 0), |image| {
        (image.width() as usize, image.height() as usize)
    })
}

fn make_description(session: &RawSession) -> CString {
    let data = json!({
        "make": session.make,
        "model": session.model,
        "width": session.width,
        "height": session.height,
        "rawWidth": session.raw_width,
        "rawHeight": session.raw_height,
        "channels": session.channels,
        "filters": session.filters,
        "rawColors": session.raw_colors,
        "cfaPattern": session.cfa_pattern,
        "cfaWidth": session.cfa_width,
        "cfaHeight": session.cfa_height,
        "bitsPerSample": session.bits_per_sample,
        "blackLevelPattern": session.black_level_pattern,
        "blackLevelWidth": session.black_level_width,
        "blackLevelHeight": session.black_level_height,
        "whiteLevels": session.white_levels,
        "activeArea": session.active_area,
        "iso": session.iso,
        "shutter": session.shutter,
        "aperture": session.aperture,
        "focalLength": session.focal_length,
        "timestamp": session.timestamp,
        "cameraMultipliers": session.camera_multipliers,
        "daylightMultipliers": [1.0, 1.0, 1.0, 1.0],
        "cameraRGB": [[1.0, 0.0, 0.0], [0.0, 1.0, 0.0], [0.0, 0.0, 1.0]],
        "thumbnailWidth": session.thumbnail_width,
        "thumbnailHeight": session.thumbnail_height
    });
    CString::new(data.to_string()).unwrap_or_default()
}

fn open_session(path: &CStr) -> Result<RawSession, String> {
    let path = path.to_str().map_err(|error| error.to_string())?;
    let path = Path::new(path);
    let source = RawSource::new(path).map_err(|error| error.to_string())?;
    let decoder = rawler::get_decoder(&source).map_err(|error| error.to_string())?;
    decoder
        .check_supported()
        .map_err(|error| error.to_string())?;
    let params = RawDecodeParams::default();
    let metadata = decoder
        .raw_metadata(&source, &params)
        .map_err(|error| error.to_string())?;
    let dummy = decoder
        .raw_image(&source, &params, true)
        .map_err(|error| error.to_string())?;

    let filters = if dummy.cpp == 1 {
        recognized_bayer(&dummy.camera.cfa.name)
    } else {
        -1
    };
    if dummy.cpp != 1 && dummy.cpp != 3 {
        return Err(format!(
            "Unsupported number of raw color planes: {}",
            dummy.cpp
        ));
    }
    if dummy.cpp == 1 && filters == -1 && !dummy.camera.cfa.is_valid() {
        return Err("The raw image has no supported CFA pattern".to_string());
    }

    let (thumbnail_width, thumbnail_height) =
        image_dimensions(decoder.thumbnail_image(&source, &params).ok().flatten());
    let (thumbnail_width, thumbnail_height) = if thumbnail_width > 0 && thumbnail_height > 0 {
        (thumbnail_width, thumbnail_height)
    } else {
        image_dimensions(decoder.preview_image(&source, &params).ok().flatten())
    };
    let capture_time = metadata
        .capture_time()
        .ok()
        .flatten()
        .and_then(|time| time.duration_since(UNIX_EPOCH).ok())
        .map_or(0, |time| time.as_millis().min(i64::MAX as u128) as i64);
    let exif = &metadata.exif;

    let mut session = RawSession {
        source,
        decoder,
        params,
        description: CString::default(),
        make: metadata.make.clone(),
        model: metadata.model.clone(),
        raw_width: dummy.camera.raw_width.max(dummy.width),
        raw_height: dummy.camera.raw_height.max(dummy.height),
        width: dummy.width,
        height: dummy.height,
        channels: if filters == -1 { 3 } else { 1 },
        filters,
        raw_colors: 3,
        cfa_pattern: dummy.camera.cfa.name.clone(),
        cfa_width: dummy.camera.cfa.width,
        cfa_height: dummy.camera.cfa.height,
        bits_per_sample: dummy.bps,
        black_level_pattern: dummy
            .blacklevel
            .levels
            .iter()
            .map(|level| level.as_f32())
            .collect(),
        black_level_width: dummy.blacklevel.width,
        black_level_height: dummy.blacklevel.height,
        white_levels: dummy.whitelevel.0.clone(),
        active_area: dummy
            .active_area
            .map(|area| [area.p.x, area.p.y, area.d.w, area.d.h]),
        iso: exif
            .iso_speed
            .or(exif.iso_speed_ratings.map(u32::from))
            .unwrap_or(0),
        shutter: {
            let seconds = ratio(exif.exposure_time);
            if seconds > 0.0 { 1.0 / seconds } else { 0.0 }
        },
        aperture: ratio(exif.fnumber),
        focal_length: ratio(exif.focal_length),
        timestamp: capture_time,
        camera_multipliers: dummy.wb_coeffs,
        thumbnail_width,
        thumbnail_height,
    };
    session.description = make_description(&session);
    Ok(session)
}

fn raw_pixels(session: &mut RawSession) -> Result<Vec<u16>, String> {
    let raw = session
        .decoder
        .raw_image(&session.source, &session.params, false)
        .map_err(|error| error.to_string())?;

    let image = if session.filters != -1 {
        raw
    } else if raw.cpp == 3 {
        raw
    } else {
        render_linear_raw(raw, &RenderOptions::default()).map_err(|error| error.to_string())?
    };

    let (width, height, channels, data) = match image.data {
        RawImageData::Integer(data) => (image.width, image.height, image.cpp, data),
        RawImageData::Float(data) => {
            let data = data
                .into_iter()
                .map(|value| {
                    let value = if value.abs() <= 1.0 {
                        value * 65535.0
                    } else {
                        value
                    };
                    value.round().clamp(0.0, 65535.0) as u16
                })
                .collect();
            (image.width, image.height, image.cpp, data)
        }
    };

    let (channels, data) = if channels == 1 && session.filters == -1 {
        let rgb = data
            .into_iter()
            .flat_map(|sample| [sample, sample, sample])
            .collect();
        (3, rgb)
    } else {
        (channels, data)
    };
    if channels != session.channels {
        return Err(format!("Unexpected decoded channel count: {channels}"));
    }
    let expected = width
        .checked_mul(height)
        .and_then(|pixels| pixels.checked_mul(channels))
        .ok_or_else(|| "Decoded raw image is too large".to_string())?;
    if data.len() != expected {
        return Err(format!(
            "Invalid decoded image buffer: expected {expected}, found {}",
            data.len()
        ));
    }

    session.width = width;
    session.height = height;
    session.description = make_description(session);
    Ok(data)
}

fn bayer_pixels(session: &mut RawSession) -> Result<(usize, usize, usize, Vec<u16>), String> {
    let raw = session
        .decoder
        .raw_image(&session.source, &session.params, false)
        .map_err(|error| error.to_string())?;
    if raw.cpp != 1 || raw.camera.cfa.width != 2 || raw.camera.cfa.height != 2 {
        return Err("The RAW image does not contain a 2x2 Bayer mosaic".to_string());
    }

    let data = match raw.data {
        RawImageData::Integer(data) => data,
        RawImageData::Float(data) => data
            .into_iter()
            .map(|value| {
                let value = if value.abs() <= 1.0 {
                    value * 65535.0
                } else {
                    value
                };
                value.round().clamp(0.0, 65535.0) as u16
            })
            .collect(),
    };
    let expected = raw
        .width
        .checked_mul(raw.height)
        .ok_or_else(|| "Decoded Bayer image is too large".to_string())?;
    if data.len() != expected {
        return Err(format!(
            "Invalid Bayer buffer: expected {expected}, found {}",
            data.len()
        ));
    }
    if raw.bps > u16::BITS as usize {
        return Err(format!(
            "Bayer data with {} bits per sample cannot be represented as unsigned 16-bit samples",
            raw.bps
        ));
    }
    Ok((raw.width, raw.height, raw.bps, data))
}

fn linear_rgb_options() -> RenderOptions {
    let mut steps = StepSet::all();
    for step in [
        ProcessingStep::BaselineExposure,
        ProcessingStep::ProfileRender,
        ProcessingStep::ToneCurve,
        ProcessingStep::CropActiveArea,
        ProcessingStep::CropDefault,
        ProcessingStep::CropUser,
        ProcessingStep::DefaultScale,
        ProcessingStep::Denoise,
        ProcessingStep::Sharpen,
        ProcessingStep::Exposure,
        ProcessingStep::AutoExposure,
        ProcessingStep::TransferFunction,
    ] {
        steps.remove(step);
    }
    RenderOptions {
        steps,
        color_space: OutputSpace::ProPhotoRgb,
        ..RenderOptions::default()
    }
}

fn linear_rgb16_pixels(session: &RawSession) -> Result<(usize, usize, Vec<u16>), String> {
    let raw = session
        .decoder
        .raw_image(&session.source, &session.params, false)
        .map_err(|error| error.to_string())?;
    let image = render(raw, &linear_rgb_options()).map_err(|error| error.to_string())?;
    if image.channels != 3 {
        return Err(format!(
            "Expected 3 linear RGB channels, found {}",
            image.channels
        ));
    }
    let expected = image
        .width
        .checked_mul(image.height)
        .and_then(|pixels| pixels.checked_mul(image.channels))
        .ok_or_else(|| "Decoded linear RGB image is too large".to_string())?;
    if image.data.len() != expected {
        return Err(format!(
            "Invalid linear RGB buffer: expected {expected}, found {}",
            image.data.len()
        ));
    }
    Ok((image.width, image.height, image.to_u16()))
}

fn extract_image(session: &RawSession, mode: c_int) -> Result<DynamicImage, String> {
    if mode == IMAGE_DEVELOPED {
        let raw = session
            .decoder
            .raw_image(&session.source, &session.params, false)
            .map_err(|error| error.to_string())?;
        return render(raw, &RenderOptions::default())
            .map_err(|error| error.to_string())?
            .to_dynamic_image()
            .ok_or_else(|| "Could not render a developed image".to_string());
    }
    let image = if mode == IMAGE_THUMBNAIL {
        session
            .decoder
            .thumbnail_image(&session.source, &session.params)
            .map_err(|error| error.to_string())?
            .or(session
                .decoder
                .preview_image(&session.source, &session.params)
                .map_err(|error| error.to_string())?)
    } else if mode == IMAGE_PREVIEW {
        session
            .decoder
            .preview_image(&session.source, &session.params)
            .map_err(|error| error.to_string())?
            .or(session
                .decoder
                .thumbnail_image(&session.source, &session.params)
                .map_err(|error| error.to_string())?)
    } else {
        return Err(format!("Unknown image mode: {mode}"));
    };
    if let Some(image) = image {
        return Ok(image);
    }

    let raw = session
        .decoder
        .raw_image(&session.source, &session.params, false)
        .map_err(|error| error.to_string())?;
    render(
        raw,
        &RenderOptions {
            demosaic: rawler::imgop::render::DemosaicQuality::Preview,
            ..RenderOptions::default()
        },
    )
    .map_err(|error| error.to_string())?
    .to_dynamic_image()
    .ok_or_else(|| "Could not render a preview image".to_string())
}

fn store_image(image: DynamicImage, output: &mut OwnedImage) {
    let image = image.to_rgb8();
    output.width = image.width();
    output.height = image.height();
    let data = image.into_raw().into_boxed_slice();
    output.channels = 3;
    output.len = data.len();
    output.data = Box::into_raw(data) as *mut u8;
}

#[unsafe(no_mangle)]
pub extern "C" fn lightzone_rawler_open(path: *const c_char) -> *mut RawSession {
    let result = catch_unwind(AssertUnwindSafe(|| {
        if path.is_null() {
            return Err("Path is null".to_string());
        }
        open_session(unsafe { CStr::from_ptr(path) })
    }));
    match result {
        Ok(Ok(session)) => Box::into_raw(Box::new(session)),
        Ok(Err(error)) => {
            set_error(error);
            ptr::null_mut()
        }
        Err(_) => {
            set_error("The RAW decoder panicked while opening the file");
            ptr::null_mut()
        }
    }
}

#[unsafe(no_mangle)]
pub extern "C" fn lightzone_rawler_close(handle: *mut RawSession) {
    if !handle.is_null() {
        drop(unsafe { Box::from_raw(handle) });
    }
}

#[unsafe(no_mangle)]
pub extern "C" fn lightzone_rawler_last_error() -> *const c_char {
    LAST_ERROR.with(|error| error.borrow().as_ptr())
}

#[unsafe(no_mangle)]
pub extern "C" fn lightzone_rawler_describe(handle: *mut RawSession) -> *const c_char {
    if handle.is_null() {
        set_error("RAW decoder handle is null");
        return ptr::null();
    }
    unsafe { (*handle).description.as_ptr() }
}

#[unsafe(no_mangle)]
pub extern "C" fn lightzone_rawler_copy_pixels(
    handle: *mut RawSession,
    output: *mut u16,
    capacity: usize,
) -> isize {
    let result = catch_unwind(AssertUnwindSafe(|| {
        if handle.is_null() || output.is_null() {
            return Err("RAW decoder handle or output buffer is null".to_string());
        }
        let session = unsafe { &mut *handle };
        let pixels = raw_pixels(session)?;
        if pixels.len() > capacity {
            return Err(format!(
                "Output buffer is too small: need {}, have {capacity}",
                pixels.len()
            ));
        }
        unsafe { ptr::copy_nonoverlapping(pixels.as_ptr(), output, pixels.len()) };
        Ok(pixels.len())
    }));
    match result {
        Ok(Ok(length)) => length.min(isize::MAX as usize) as isize,
        Ok(Err(error)) => {
            set_error(error);
            -1
        }
        Err(_) => {
            set_error("The RAW decoder panicked while decoding the image");
            -1
        }
    }
}

#[unsafe(no_mangle)]
pub extern "C" fn lightzone_rawler_bayer(
    handle: *mut RawSession,
    output: *mut OwnedBayer,
) -> c_int {
    if handle.is_null() || output.is_null() {
        set_error("RAW decoder handle or Bayer output is null");
        return -1;
    }
    unsafe { ptr::write(output, OwnedBayer::default()) };
    let result = catch_unwind(AssertUnwindSafe(|| {
        let session = unsafe { &mut *handle };
        let (width, height, bits_per_sample, samples) = bayer_pixels(session)?;
        let width = u32::try_from(width).map_err(|_| "Bayer width exceeds ABI limits")?;
        let height = u32::try_from(height).map_err(|_| "Bayer height exceeds ABI limits")?;
        let bits_per_sample =
            u32::try_from(bits_per_sample).map_err(|_| "Bayer bit depth exceeds ABI limits")?;
        let data = samples.into_boxed_slice();
        let output = unsafe { &mut *output };
        output.len = data.len();
        output.width = width;
        output.height = height;
        output.bits_per_sample = bits_per_sample;
        output.data = Box::into_raw(data) as *mut u16;
        Ok::<(), String>(())
    }));
    match result {
        Ok(Ok(())) => 0,
        Ok(Err(error)) => {
            set_error(error);
            -1
        }
        Err(_) => {
            set_error("The RAW decoder panicked while decoding the Bayer image");
            -1
        }
    }
}

#[unsafe(no_mangle)]
pub extern "C" fn lightzone_rawler_linear_rgb16(
    handle: *mut RawSession,
    output: *mut OwnedRgb16,
) -> c_int {
    if handle.is_null() || output.is_null() {
        set_error("RAW decoder handle or linear RGB output is null");
        return -1;
    }
    unsafe { ptr::write(output, OwnedRgb16::default()) };
    let result = catch_unwind(AssertUnwindSafe(|| {
        let session = unsafe { &*handle };
        let (width, height, samples) = linear_rgb16_pixels(session)?;
        let width = u32::try_from(width).map_err(|_| "Linear RGB width exceeds ABI limits")?;
        let height = u32::try_from(height).map_err(|_| "Linear RGB height exceeds ABI limits")?;
        let data = samples.into_boxed_slice();
        let output = unsafe { &mut *output };
        output.len = data.len();
        output.width = width;
        output.height = height;
        output.channels = 3;
        output.data = Box::into_raw(data) as *mut u16;
        Ok::<(), String>(())
    }));
    match result {
        Ok(Ok(())) => 0,
        Ok(Err(error)) => {
            set_error(error);
            -1
        }
        Err(_) => {
            set_error("The RAW decoder panicked while rendering linear RGB");
            -1
        }
    }
}

#[unsafe(no_mangle)]
pub extern "C" fn lightzone_rawler_free_rgb16(data: *mut u16, len: usize) {
    if !data.is_null() {
        let slice = ptr::slice_from_raw_parts_mut(data, len);
        drop(unsafe { Box::from_raw(slice) });
    }
}

#[unsafe(no_mangle)]
pub extern "C" fn lightzone_rawler_free_bayer(data: *mut u16, len: usize) {
    if !data.is_null() {
        let slice = ptr::slice_from_raw_parts_mut(data, len);
        drop(unsafe { Box::from_raw(slice) });
    }
}

#[unsafe(no_mangle)]
pub extern "C" fn lightzone_rawler_image(
    handle: *mut RawSession,
    mode: c_int,
    output: *mut OwnedImage,
) -> c_int {
    if handle.is_null() || output.is_null() {
        set_error("RAW decoder handle or image output is null");
        return -1;
    }
    unsafe { ptr::write(output, OwnedImage::default()) };
    let result = catch_unwind(AssertUnwindSafe(|| {
        extract_image(unsafe { &*handle }, mode)
    }));
    match result {
        Ok(Ok(image)) => {
            store_image(image, unsafe { &mut *output });
            0
        }
        Ok(Err(error)) => {
            set_error(error);
            -1
        }
        Err(_) => {
            set_error("The RAW decoder panicked while extracting an embedded image");
            -1
        }
    }
}

#[unsafe(no_mangle)]
pub extern "C" fn lightzone_rawler_free_image(data: *mut u8, len: usize) {
    if !data.is_null() {
        let slice = ptr::slice_from_raw_parts_mut(data, len);
        drop(unsafe { Box::from_raw(slice) });
    }
}

#[cfg(test)]
mod tests {
    use super::*;

    #[test]
    fn linear_rgb_options_keep_calibration_and_demosaicing_without_encoding() {
        let options = linear_rgb_options();
        assert_eq!(options.color_space, OutputSpace::ProPhotoRgb);
        for step in [
            ProcessingStep::Rescale,
            ProcessingStep::Demosaic,
            ProcessingStep::WhiteBalance,
            ProcessingStep::Calibrate,
        ] {
            assert!(options.steps.contains(step));
        }
        for step in [
            ProcessingStep::BaselineExposure,
            ProcessingStep::ProfileRender,
            ProcessingStep::ToneCurve,
            ProcessingStep::TransferFunction,
        ] {
            assert!(!options.steps.contains(step));
        }
    }
}
