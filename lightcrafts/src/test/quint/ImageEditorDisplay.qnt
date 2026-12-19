module ImageEditorDisplay {
  // Two tile indices and two request slots are enough to model a batched
  // request, a partial completion, and overlapping repaint requests.
  pure val TILES = Set(0, 1)
  pure val SLOTS = Set(0, 1)
  pure val CLIPS = Set(Set(0), Set(1), Set(0, 1))
  pure val NONE = -1

  type State = {
    generation: int,
    visible: Set[int],
    valid: Set[int],
    rendered: Set[int],
    background: int -> int,
    displayed: int -> int,
    requests: int -> Set[int],
    remaining: int -> Set[int],
    jobs: int -> Set[int],
    callbacks: Set[(int, int)],
    repaintPending: bool,
  }

  var s: State

  action init = s' = {
    generation: 0,
    visible: TILES,
    valid: Set(),
    rendered: Set(),
    background: TILES.mapBy(_ => NONE),
    displayed: TILES.mapBy(_ => NONE),
    requests: SLOTS.mapBy(_ => Set()),
    remaining: SLOTS.mapBy(_ => Set()),
    jobs: SLOTS.mapBy(_ => Set()),
    callbacks: Set(),
    repaintPending: true,
  }

  // ImageEditorDisplay.set, with distinct image identities and equal bounds.
  action setImage = all {
    s.generation == 0,
    s' = s.with("generation", 1)
      .with("valid", Set())
      .with("rendered", Set())
      .with("requests", SLOTS.mapBy(_ => Set()))
      .with("remaining", SLOTS.mapBy(_ => Set()))
      .with("jobs", SLOTS.mapBy(_ => Set()))
      .with("repaintPending", true),
  }

  // A scroll or exposure can change the visible clip and request a repaint.
  action setVisible(visible) = all {
    CLIPS.contains(visible),
    s' = s.with("visible", visible).with("repaintPending", true),
  }

  // paintComponent, drawBackgroundTile, and updateTileComputingStatus.
  action paint(clip) = {
    val staleValid = clip.filter(t =>
      s.valid.contains(t) and not(s.rendered.contains(t))
        and s.background.get(t) == NONE)
    val nowValid = s.valid.exclude(staleValid).union(clip.intersect(s.rendered))
    val requested = s.requests.get(0).union(s.requests.get(1))
    val newTiles = clip.exclude(nowValid).exclude(requested)
    val slot = if (s.requests.get(0) == Set()) 0 else 1
    val newBackground = TILES.mapBy(t =>
      if (clip.contains(t) and s.rendered.contains(t)
          and (not(s.valid.contains(t)) or s.background.get(t) == NONE))
        s.generation
      else s.background.get(t))
    val newDisplayed = TILES.mapBy(t =>
      if (not(clip.contains(t))) s.displayed.get(t)
      else if (not(s.valid.contains(t)) and s.rendered.contains(t)) s.generation
      else if (s.background.get(t) != NONE) s.background.get(t)
      else if (s.rendered.contains(t)) s.generation
      else NONE)
    val missing = clip.exists(t => newDisplayed.get(t) == NONE)
    all {
      CLIPS.contains(clip),
      clip.subseteq(s.visible),
      newTiles == Set() or s.requests.get(slot) == Set(),
      s' = s.with("valid", nowValid)
        .with("background", newBackground)
        .with("displayed", newDisplayed)
        .with("requests", if (newTiles == Set()) s.requests else s.requests.set(slot, newTiles))
        .with("remaining", if (newTiles == Set()) s.remaining else s.remaining.set(slot, newTiles))
        .with("jobs", if (newTiles == Set()) s.jobs else s.jobs.set(slot, newTiles))
        .with("repaintPending", missing),
    }
  }

  // A successful scheduler callback handles one tile and posts an EDT event.
  action complete(slot, tile) = {
    val left = s.remaining.get(slot).exclude(Set(tile))
    all {
      SLOTS.contains(slot),
      TILES.contains(tile),
      s.jobs.get(slot).contains(tile),
      s' = s.with("rendered", s.rendered.union(Set(tile)))
        .with("jobs", s.jobs.set(slot, s.jobs.get(slot).exclude(Set(tile))))
        .with("remaining", s.remaining.set(slot, left))
        .with("requests", s.requests.set(slot, left))
        .with("callbacks", s.callbacks.union(Set((s.generation, tile)))),
    }
  }

  // A failed tile leaves the outstanding request so a later paint can retry it.
  action failTile(slot, tile) = all {
    SLOTS.contains(slot),
    TILES.contains(tile),
    s.jobs.get(slot).contains(tile),
    val left = s.remaining.get(slot).exclude(Set(tile))
    s' = s.with("jobs", s.jobs.set(slot, s.jobs.get(slot).exclude(Set(tile))))
      .with("remaining", s.remaining.set(slot, left))
      .with("requests", s.requests.set(slot, left)),
  }

  // An old image's queued event is rejected by repaintTile.
  action deliver(generation, tile) = all {
    s.callbacks.contains((generation, tile)),
    s' = s.with("callbacks", s.callbacks.exclude(Set((generation, tile))))
      .with("repaintPending", s.repaintPending or generation == s.generation),
  }

  action evictRendered(tile) = all {
    s.rendered.contains(tile),
    s' = s.with("rendered", s.rendered.exclude(Set(tile))),
  }

  action evictBackground(tile) = all {
    TILES.contains(tile),
    s.background.get(tile) != NONE,
    s' = s.with("background", s.background.set(tile, NONE)),
  }

  action step = {
    nondet tile = TILES.oneOf()
    nondet slot = SLOTS.oneOf()
    nondet clip = CLIPS.oneOf()
    nondet generation = Set(0, 1).oneOf()
    any {
      setImage,
      setVisible(clip),
      paint(clip),
      complete(slot, tile),
      failTile(slot, tile),
      deliver(generation, tile),
      evictRendered(tile),
      evictBackground(tile),
    }
  }

  val requestAccounting = SLOTS.forall(slot =>
    s.jobs.get(slot).subseteq(s.remaining.get(slot))
      and s.remaining.get(slot).subseteq(s.requests.get(slot))
      and (s.requests.get(slot) == Set()) == (s.remaining.get(slot) == Set()))

  val noDuplicateRequests =
    s.requests.get(0).intersect(s.requests.get(1)) == Set()

  // Recovery properties expected of the fixed implementation.
  val noFailedRequestBlocksRetry = TILES.forall(t =>
    not(s.visible.contains(t) and not(s.valid.contains(t))
      and not(s.rendered.contains(t))
      and SLOTS.exists(r => s.remaining.get(r).contains(t) and not(s.jobs.get(r).contains(t)))))

  val noLostValidTile = TILES.forall(t =>
    not(s.visible.contains(t) and s.displayed.get(t) == NONE
      and s.valid.contains(t) and not(s.rendered.contains(t))
      and s.background.get(t) == NONE
      and not(SLOTS.exists(r => s.remaining.get(r).contains(t)))))

  run successfulBatchTest = init
    .then(paint(TILES))
    .then(complete(0, 0))
    .then(deliver(0, 0))
    .then(paint(Set(0)))
    .expect(s.displayed.get(0) == 0 and s.valid.contains(0)
      and s.remaining.get(0) == Set(1) and requestAccounting)
    .then(complete(0, 1))
    .then(deliver(0, 1))
    .then(paint(TILES))
    .expect(s.valid == TILES and s.requests.get(0) == Set()
      and s.displayed.get(1) == 0)

  run failedTileCanBeRetriedTest = init
    .then(paint(TILES))
    .then(failTile(0, 0))
    .then(paint(TILES))
    .expect(noFailedRequestBlocksRetry
      and s.requests.get(0) == Set(1) and s.requests.get(1) == Set(0)
      and s.jobs.get(1).contains(0))

  run handledTileCanBeRetriedAfterEvictionTest = init
    .then(paint(TILES))
    .then(complete(0, 0))
    .then(evictRendered(0))
    .then(failTile(0, 1))
    .then(deliver(0, 0))
    .then(paint(Set(0)))
    .expect(s.displayed.get(0) == NONE and not(s.valid.contains(0))
      and s.requests.get(0) == Set(0) and s.remaining.get(0).contains(0)
      and s.jobs.get(0) == Set(0) and s.requests.get(1) == Set())

  run separateRequestsTest = init
    .then(paint(Set(0)))
    .then(paint(Set(1)))
    .expect(s.requests.get(0) == Set(0) and s.requests.get(1) == Set(1)
      and noDuplicateRequests)
    .then(complete(1, 1))
    .then(deliver(0, 1))
    .then(paint(Set(1)))
    .expect(s.displayed.get(1) == 0 and s.remaining.get(0) == Set(0))

  run evictedValidTileTest = init
    .then(paint(Set(0)))
    .then(complete(0, 0))
    .then(deliver(0, 0))
    .then(paint(Set(0)))
    .then(evictRendered(0))
    .then(evictBackground(0))
    .then(paint(Set(0)))
    .expect(noLostValidTile and s.displayed.get(0) == NONE
      and not(s.valid.contains(0))
      and s.requests.get(0) == Set(0) and s.jobs.get(0) == Set(0))

  run oldCallbackTest = init
    .then(paint(Set(0)))
    .then(complete(0, 0))
    .then(setImage)
    .then(paint(Set(1)))
    .then(complete(0, 1))
    .then(deliver(1, 1))
    .then(paint(Set(1)))
    .expect(not(s.repaintPending))
    .then(deliver(0, 0))
    .expect(s.generation == 1 and not(s.valid.contains(0))
      and not(s.rendered.contains(0)) and not(s.repaintPending))

  run staleBackgroundTest = init
    .then(paint(Set(0)))
    .then(complete(0, 0))
    .then(deliver(0, 0))
    .then(paint(Set(0)))
    .then(setImage)
    .then(paint(Set(0)))
    .expect(s.displayed.get(0) == 0 and not(s.valid.contains(0))
      and s.jobs.get(0).contains(0))
}
