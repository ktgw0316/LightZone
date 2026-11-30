package com.lightcrafts.ui.prefs

import com.lightcrafts.application.prefs.PreferencesEffect
import com.lightcrafts.application.prefs.PreferencesMessage
import com.lightcrafts.image.export.ImageExportOptions
import java.util.function.Consumer

interface PreferencesEffectHandler {
    fun handle(
        effect: PreferencesEffect,
        selectedExportOptions: ImageExportOptions,
        dispatch: Consumer<PreferencesMessage>,
        ui: PreferencesUi
    )
}
