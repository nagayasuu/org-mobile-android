# Changelog

## Unreleased

### Added

- Browse eight sample notes, search by text, filter by tag, pin notes and check off items. Changes last until the app process exits.

### Changed

- After pinning or unpinning a note in detail, the card returns to its original position before moving to its new section.

- Animate notes moving into the pinned section and back to their original positions when unpinned.

- Rounded the pin icons on note cards and in note details.

- Expand the selected note over 300 ms with a gentle start, faster middle and smooth stop. Fade the list out early to reduce overlap with the incoming detail text. Collapse the card back into the list when returning.

- Revised the English wording in the sample notes.

- Fade scrolling notes behind an opaque white search panel with a soft shadow and a rounded search field with a focus outline.

- Apply tag filters immediately without a ripple or color animation.

- Changed the Android version name from `1.0` to `0.1.0` to indicate initial development.

- Removed the pin icon beside the Pinned heading in the note list.

- Reduced the spacing between cards and the side margins in the note list.

- Slightly reduced the corner radius of cards in the note list.

- Made checkboxes smaller. Tapping a checklist item in the note list opens the note, where its checked state can be changed.

### Fixed

- Fixed the no-results icon by using a plain magnifying glass.
