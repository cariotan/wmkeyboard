---
trigger: always_on
description: Automatically restore any 0-byte tracked files from HEAD without asking
---

# Auto-Restore 0-Byte Tracked Files

Whenever you encounter any tracked file in the working tree that has been truncated to **0 bytes** (while non-empty in `HEAD`):

- Immediately restore it from `HEAD` using `git checkout HEAD -- <path>` **without asking the user**.
- Do not pause, warn, or ask for confirmation before restoring 0-byte tracked files.
