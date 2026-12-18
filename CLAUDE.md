# Notes for Claude

## Voices: keep women and men even
Richard wants an even split between the woman's and the man's recorded voice everywhere a learner listens and speaks. Keep it that way in all new content and features:
- **Speaking items** (`speak_repeat`, `shadow`, `speak_respond`, `minimal_pair_say`) alternate automatically through each unit (`content/SpeakingVoices.kt`, mirrored in `tools/audio/render_pack.py`). Don't hard-code a voice for them.
- **Conversazioni**: every scene sets `partnerVoice` (`woman` or `man`) to match the role, and the scenes stay at most one apart. When adding a scene, use whichever voice is behind. `SpeakingVoicesTest` enforces both rules.
- Any new feature that speaks two roles should offer both voices about equally.
