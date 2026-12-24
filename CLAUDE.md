# Notes for Claude

## Voices: keep women and men even
Richard wants an even split between the woman's and the man's recorded voice everywhere a learner listens and speaks. Keep it that way in all new content and features:
- **Every other line** (flashcards, examples, listening, readings, drill models, "Listen and say it") has no set speaker: leave `second` unset (null) and `AudioKey.autoVoice` gives it the woman's or the man's voice by its text, half each, mirrored by `auto_voice` in `render_pack.py`. When the words show who is talking ("Mi chiamo Elisa", "sono arrivato"), `SpeakerGender` picks that voice first, in both places. In a recording with two people, put ` — ` between their turns so each gets a voice. Only pass `second = true/false` when the role has a gender.
- **Speaking items** (`speak_repeat`, `shadow`, `speak_respond`, `minimal_pair_say`) alternate automatically through each unit (`content/SpeakingVoices.kt`, mirrored in `tools/audio/render_pack.py`). Don't hard-code a voice for them.
- **Conversazioni**: every scene sets `partnerVoice` (`woman` or `man`) to match the role, and the scenes stay at most one apart. When adding a scene, use whichever voice is behind. `SpeakingVoicesTest` enforces both rules.
- **Lesson role-plays**: `partnerVoice` (`woman` or `man`, default `man`) matches the partner, a turn's `voice` covers a second partner, and the course stays within two of even (`SpeakingVoicesTest`).
- **Recorded lines must match what the app says, character for character.** `tools/audio/render_pack.py` collects every line the app speaks; when a feature speaks new text (or changes how text is built, like `{name}` or `{slot}` filling), mirror it there or the app falls back to the phone's voice.
- Any new feature that speaks two roles should offer both voices about equally.
- **Stress:** the voices sometimes say "sabàto". `tools/audio/stress.py` hears it, and the voice run records such a line again by itself. `stress.py check <packs> --retake` lists the wrong recordings already published, so that the next run replaces them.
