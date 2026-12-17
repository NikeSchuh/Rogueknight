# The red thread (T128)

The skeletal fingers curl around Elin's cuff. She pinches the red thread
with her free hand, pulls it taut, and tears it. One end curls after her;
the other falls to the hearth floor. The animation uses the existing
west-facing Elin and Veyr palette and exact native silhouettes. Neither
the cast nor the camera changes at the start of the clip.

- Stable ID: `art.cinematic.nightmare.thread-tear`.
- Assets: `cinematics/nightmare/thread-tear.png` and matching JSON. The art
  is original to Rogueknight and builds on the in-repo Elin and Veyr sheets;
  no external source material. No separate public reuse license declared.
- 12 untinted RGBA cells, 104 × 80 px each, on one 1248 × 80 px strip.
  Nearest filtering, no padding, no mipmaps. Use row 0, top-left pivot
  [32,64], world origin (132,57), and no loop. Keep the 320 × 180 camera.
- Use this clip across ticks [372,474). **Replace** all older sprites in
  that window for Elin, Veyr, and the still `hearth-thread.png`. Otherwise
  they will double over the composite. Keep hearth plate, the shadow under
  this clip, captions, and audio unchanged. The frame at tick 372 matches
  the two actors' composite at tick 371. At 474 the bell shot takes over.
- Timings by column: `7, 8, 8, 9, 10, 5, 6, 8, 8, 9, 11, 13` simulation
  ticks. The split is visible from tick 414 (column 5); no audio or
  gameplay event is required. Cell-local markers in the sidecar document
  contact, free hand, and both feet, not collision boxes.
