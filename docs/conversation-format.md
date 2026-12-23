# Conversation scenes and oral rehearsal papers

Scenes live in `app/src/main/assets/conversations/<id>.json`, rehearsal orals in `app/src/main/assets/oral/<id>.json`. Both are plain data: the engine is in `domain/conversation`, the oral screen in `ui/oral`. The unit tests in `ConversationEngineTest` check every scene on build.

## Scene

```json
{
  "id": "a1-bar", "title": "Al bar", "level": "A1",
  "setting": "English sentence that sets the scene", "goal": "What the learner must achieve",
  "partner": "il barista", "minutes": 4,
  "partnerVoice": "man",
  "slots": { "drink": ["un caffè", "un cappuccino"] },
  "start": "greet",
  "states": [
    { "id": "greet",
      "say": ["Buongiorno! Cosa prendi?", "Ciao! Dimmi, cosa ti porto?"],
      "expect": [ { "match": ["caffè", "espresso"], "next": "food", "reply": ["Un caffè? Subito!"], "capture": "drink" } ],
      "reprompt": ["Scusa, cosa prendi?"],
      "hint": "English help shown when stuck", "model": "Vorrei un cappuccino, per favore.",
      "otherwise": "what" },
    { "id": "bye", "say": ["Arrivederci!"], "goal": true, "expect": [ ... ], "otherwise": "end" },
    { "id": "end", "say": ["A presto!"], "end": true }
  ],
  "phrases": [ { "it": "Vorrei…", "en": "I would like…" } ]
}
```

- **The branch most of whose words were said wins**; the order only breaks ties, so put specific answers before general ones. Polite words ("per favore", "sì") count little, and naming a `capture` option counts most.
- **Denied words do not count**: "non ho mai lavorato" does not match "lavorato". To listen for a refusal, put the denial in the pattern ("non posso", "mai", "no"). When only denied words fit, the scene goes on but the reply is a neutral "Capisco.", never praise.
- `match` words match when equal, one letter off, or sharing a stem of 5+ letters; a phrase needs all its words, in any order. Accents and apostrophes are ignored.
- `partnerVoice`: `"woman"` or `"man"` (default), matching the role, so the partner speaks in the learner's chosen woman's or man's recorded voice. **The scenes must stay evenly split between women and men partners (at most one apart)**; `SpeakingVoicesTest` fails otherwise. When adding a scene, give it whichever voice is behind.
- `{slot|default}` in any line is filled from what the learner said (`capture`), else the default. List every option under `slots`, so the voice pack can render each variant.
- `otherwise` is where a learner who cannot answer after three tries is taken. Every state needs one unless it is an `end`.
- Exactly the states reached by the learner's answers must reach a `goal` state and then an `end`.
- Every non-end state needs a `model` that the engine understands; the test feeds the models through the scene and checks it finishes with the goal reached.
- `"open": true` marks a question that any real answer satisfies (an opinion, an experience). An answer of at least `minContent` content words (default 3) that no branch lists goes to `otherwise`; a shorter one is met once with a line of `followUp`, or a general one.
- `"anything": true` marks a question where whatever is said is right (a name, a town, a phone number): it always goes on, with no praise unless a branch fits.
- `"invitesQuestions": true` marks "Ha qualche domanda?": once a `faq` question is answered the scene goes on.
- `"faq": [{ "match": ["carta"], "say": ["Sì, può pagare con la carta."] }]` on the scene answers the learner's own questions at any moment; the pending question is then repeated.
- `assets/partner/lines.json` holds the short lines every partner shares. Keep them free of tu and Lei, since they serve every scene.
- The goal counts only when at least half the questions were answered, so skipping through a scene does not reach it.
- Built in, for every scene: "può ripetere?" repeats the last line slowly, "come si dice…?" and "che significa…?" look the word up, "un momento" and "non lo so" are not misses, and common slips (un acqua, ho andato, sono 25 anni, credo che è…) are noted at the end.

## Oral rehearsal paper

`presentation`, `photo`, `text` and `roleplay` tasks with `examiner` lines, `material`, `cues`, `followUps`, `modelAnswer` and `minSeconds`/`maxSeconds`. A photo task names an `image` in `assets/scenes` (without `.webp`); its `material` then says what the picture shows, stays folded on screen and is read by TalkBack. The pictures are drawn by `tools/art/scenes.py`.

## Twists

`twists` is what goes differently when a scene is played again: each has a `setting` (one English sentence, shown after the scene's own) and `states` that replace the scene's by `id` or are added to it. The first visit is always the plain scene; after that the twists and the plain scene take turns (`Scenario.twistAt`). A twist never changes the opening state. `ScenarioCheck` and `TwistTest` check the scene with each twist in it, and `render_pack.py` records its lines.
