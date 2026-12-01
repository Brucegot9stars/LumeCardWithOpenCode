# Card design and automatic presentation

Keep one retrieval target per card. Preserve negation, exceptions, quantities and units.
For a chapter, group by conceptual topic rather than splitting at arbitrary text length.
Maintain the requested audience/language; do not manufacture answers from section titles.
Include source locators in the plan's `source`; the helper stores this in metadata.
If a source contradicts itself, flag it and request clarification rather than guessing.

Prefer BASIC for concepts and Q&A. Choose REVERSED only for genuinely symmetric pairs
(word ↔ translation), never a many-to-one definition. Use CLOZE for facts needing context.
Use MULTIPLE_CHOICE only when the source or user supplies credible alternatives; avoid
invented factual distractors. For TRUE_FALSE, write one claim that the source can verify,
preserve any qualifiers, and provide a brief reason or the corrected fact. When an image is
part of the question, place it on the front. Use the back for an image that gives away the answer.
MARKDOWN suits code and structured comparisons. Basic is
the fallback when evidence for a specialized format is absent.

The helper chooses choice for explicit options, then cloze markers, then bidirectional,
then Markdown structure, otherwise BASIC. Explicit `type` wins and is validated.
For plain BASIC/REVERSED content with no newline and both faces ≤100 characters, choose
both centering flags and 24sp; otherwise choose non-centered and 16sp. Prefer sans-serif
for multilingual text; code requests monospace. For MARKDOWN, renderer control supersedes
these metadata preferences. Respect user overrides; font size stays in the app's 12–120sp
range. These are initial heuristics, not a guarantee of fit on every device. Preview long
cards in the app and split dense cards before increasing font size.

Use the format-specific extraction workflow in documents.md before authoring. Read
coverage and warnings, preserve source locators, and keep a clear unprocessed-source
list. Scans need OCR/vision. Do not silently skip unreadable pages or equate text-only
extraction with complete visual understanding of the document.

## Images (0.4.1, per-image flags in 0.4.2, local embedding in 0.4.4)

The app can display images on cards, but this skill has no automatic image extraction.
Author images only when they are genuinely available and useful:

- **Only use explicit sources**: a local image file the user actually supplied (0.4.4:
  put its path in `media[].sourcePath` and build with `build_deck.py package … out.lumecard`,
  which embeds the bytes and derives `filePath` from their SHA-1), or an https image URL
  actually present in the material. Never fabricate a URL, guess a file name, or copy
  `![alt](...)` Markdown into a card field. A local `filePath` alone names a file the
  archive cannot carry and is rejected; `file://`/`content://` URIs are rejected for the
  same reason even though the app itself can display them.
- **Local image checklist**: each `sourcePath` must be a real regular file (not a symlink),
  PNG/JPEG/GIF/WebP/BMP with a valid format header and real image data — a file containing
  only a magic-number prefix is rejected as truncated. SVG must be converted first — neither
  the desktop nor the Android decoder can render it. The per-image cap is 64 MiB.
- **When to add one**: the image carries information the text cannot (diagram, map,
  formula, screenshot) and the card's retrieval target depends on it. Skip decorative
  images. Keep `front`/`back` self-contained: the text must still make sense alone.
- **Caption**: write a short factual caption; do not put the answer into the caption
  if that gives away the card.
- **Face**: set card-level `mediaTarget` to `both` (default), `front` or `back`. For a
  "identify this diagram" card put the image on `front`; for an answer diagram use
  `back`. Per-image targets are not supported — split into two cards if needed.
- **Alignment**: `alignment` is per image (`start` / `center` / `end`, default `center`).
  Leave it at `center` unless the material's layout carries meaning — a labelled
  left-hand figure or a right-floated detail only reads correctly on that side. Do not
  alternate alignment for visual variety: the default centering is the safe choice.
- **Compression**: `compress` (default `true`) records whether an oversized source is
  downscaled to fit the app's 2048-pixel limit. Only set `false` when the image is meant
  to be read at full resolution — a fine-lined diagram, a dense screenshot or a formula
  where downscaling destroys legibility. Re-encoding never happens for images the user
  imported without it, so this flag is honest about what will happen on import.
- **Limits**: no automatic OCR of scanned images, no inline Markdown/HTML images, no
  http URLs, no image occlusion. If a source image cannot be read or referenced safely,
  note it as unprocessed and leave `media` empty rather than inventing a substitute.
