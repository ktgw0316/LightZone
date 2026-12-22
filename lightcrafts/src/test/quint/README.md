# Image editor tile display model

`ImageEditorDisplay.qnt` is a finite abstraction of tile display and recovery;
it does not execute the Java code.

## Code correspondence

| Model | Java |
| --- | --- |
| `setImage` | [`ImageEditorDisplay.set`](../../lightcrafts/src/main/java/com/lightcrafts/model/ImageEditor/ImageEditorDisplay.java) cancels requests, changes the source and clears the valid flags. |
| `paint` | `paintComponent`, `drawBackgroundTile`, `updateTileComputingStatus`, and [`TileManager.queueTiles`](../../lightcrafts/src/main/java/com/lightcrafts/model/ImageEditor/TileManager.java). |
| `complete`, `failTile` | [`LCTileScheduler.RequestJob`](../../lightcrafts/src/main/java/com/lightcrafts/jai/utils/LCTileScheduler.java), `TileManager.tileComputed` and `tileComputationFailure`. |
| `deliver` | `LCTileHandler` posts an event; `repaintTile` rejects an event for an old image. |
| `evictRendered`, `evictBackground` | The tile cache no longer returns a tile, or a [`SoftValueHashMap`](../../lightcrafts/src/main/java/com/lightcrafts/utils/SoftValueHashMap.java) value is reclaimed. |

`requests` and `remaining` contain tiles that are still eligible for
deduplication and have not yet been handled; `jobs` tracks computations that
can still complete. `PaintRequest` keeps its original batch, but
`PaintRequest.hasTile` no longer treats a completed or failed tile as pending,
so a later paint can retry it.
The `background` and `displayed` maps use `-1` for no tile and `0` or `1` for
the image generation. An old background is intentionally retained across a
same-bounds image change, as in the Java code.

## Scope and assumptions

- Two tiles, two simultaneous request slots, and at most one image change
  between distinct image objects with equal bounds. The state space is bounded;
  results are not proofs for arbitrary image sizes or executions.
- A cache eviction means a subsequent lookup returns no tile, including from
  any disk-backed cache. This is a modeled possibility, not a claim that every
  memory eviction makes the tile unavailable.
- A successful calculation puts the tile in the rendering cache and queues an
  EDT notification atomically. An EDT notification for the current image is
  abstracted to a repaint request; `paintImmediately`, the timer, Swing repaint
  coalescing, and arbitrary external paints are not modeled in detail.
  Notifications are a set rather than an ordered queue.
- A paint uses a nonempty whole-tile clip. Pixel geometry, HiDPI transforms,
  partial tile clipping, image conversion, draw failures, background images,
  scheduler priority, and prefetch are outside this model.
- Canceled in-flight jobs, multiple scheduler requests sharing a callback, the
  interval between a cache write and its callback, and Java memory-model or
  locking behavior are not modeled. No fairness or eventual-display property
  is assumed or verified.

The model's transitions are abstractions: a counterexample is a hypothesis
about the Java implementation and needs confirmation with an implementation
test or runtime trace. Conversely, a passing check does not exclude other bugs.

## Running

With Quint 0.35.0:

```shell
quint typecheck ImageEditorDisplay.qnt
quint test ImageEditorDisplay.qnt --max-samples=1
quint verify ImageEditorDisplay.qnt --invariants requestAccounting noDuplicateRequests --max-steps=8
```

`requestAccounting` checks request bookkeeping and `noDuplicateRequests`
checks deduplication within this model. `verify` uses Apalache and the step
bound shown; it may need to download the local model-checking backend.
`quint run` is random simulation rather than exhaustive model checking.

The recovery invariants should hold for the corrected model:

```shell
quint verify ImageEditorDisplay.qnt --invariant noFailedRequestBlocksRetry --max-steps=4
quint verify ImageEditorDisplay.qnt --invariant noLostValidTile --max-steps=7
```

- `noFailedRequestBlocksRetry`: after a tile computation fails, it is removed
  from the active request's deduplication set, allowing a later paint to
  enqueue it again.
- `noLostValidTile`: after both the rendered tile and its cached background
  disappear, the next paint clears the stale valid flag and queues a new
  computation. The invariant describes the post-paint state; eviction can be
  detected only when the tile is painted again.

The named Quint tests exercise successful partial and separate requests,
retrying failed and evicted tiles, rejection of an old image callback, and
deliberate reuse of an old background.
