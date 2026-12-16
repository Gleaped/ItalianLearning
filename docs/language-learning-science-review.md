# Language-learning science vs. the Italiano app (2026-12-16)

Research brief for Richard. Question: what do modern studies say about how adults learn a foreign language, and where does the current app (main at `9c3ec5d`, 4,292 exercises) match or miss it?

## How much to trust this

- I read **abstracts and result summaries** of the sources linked below, not every paper in full. Where a figure comes from my memory and not from a page I opened, it is marked *(recalled)*.
- Meta-analyses of language teaching are noisy. Many included studies are short, small and use English as the target language. The same caution applies to the AI chatbot findings, which are the newest and least tested.
- I did not research everything. Not yet covered: sleep and timing of study, motivation theory, input enhancement, writing feedback (the search returned no readable results), and Italian-specific learner errors for English speakers. Listed at the end as a possible second round.

## 1. What the evidence says, and what it means for the app

| # | Finding | Strength | Source |
|---|---|---|---|
| 1 | **Spacing helps only when retrieval succeeds.** Spaced practice (the lag effect) in L2 vocabulary worked through effortful *and successful* retrieval. Failed retrieval, or simply longer study time, gave little. | Experimental, one lab line | [Applied Psycholinguistics](https://www.cambridge.org/core/product/4D03D1F5169B719D90F14BBE474015F5) |
| 2 | **Typing an answer beats silently recalling it, mainly for complex items.** Overt vs covert retrieval g about 0.3 to 0.5 for definitions, near equal for simple word pairs. Not a language study. | Moderate, indirect | [Rivers et al. 2025](https://link.springer.com/article/10.1007/s10648-025-10040-4) |
| 3 | **FSRS predicts recall better than SM-2** in a benchmark of about 350 million reviews. The author warns SM-2 was never built to predict recall, so it is not a fair fight. | Strong for prediction, none for learning outcomes | [Benchmark](https://expertium.github.io/Benchmark.html) |
| 4 | **Vocabulary coverage gates listening.** About 98% coverage was needed for advanced learners' listening tests; vocabulary breadth and depth predicted about half of listening score variance. English, 115 Danish learners. | Moderate | [Stæhr 2009](https://www.cambridge.org/core/journals/studies-in-second-language-acquisition/article/vocabulary-knowledge-and-advanced-listening-comprehension-in-english-as-a-foreign-language/876C52338E1998800443F38B64DD98AE) |
| 5 | **Extensive reading works, slowly.** After correcting selection bias, one semester gives d = 0.37 (22 studies, 6,806 learners). Effects grow with duration: d = 0.25 (one semester), 0.45 (two), 0.92 (over a year). Higher-proficiency learners gained more (0.71 vs 0.30). | Good | [Hamada 2020](https://pmc.ncbi.nlm.nih.gov/articles/PMC7188915) |
| 6 | **Pronunciation teaching works, especially long and with feedback.** 86 reports, d about 0.8 to 0.9. Longer treatments, feedback and controlled measures gave larger effects. | Good | [Lee, Jang & Plonsky](https://experts.nau.edu/en/publications/the-effectiveness-of-second-language-pronunciation-instruction-a-/) |
| 7 | **High-variability phonetic training (HVPT) works and lasts.** 79 studies, g = 0.71 after publication-bias adjustment, kept for 0.5 to 6 months. Identification tasks beat discrimination. Gains level off after about 400 minutes. About six talkers looked best. Transfer to new words and talkers is real but small. | Good for perception | [SSLA 2025 meta-analysis](https://resolve.cambridge.org/core/journals/studies-in-second-language-acquisition/article/high-variability-phonetic-training-hvpt-a-metaanalysis-of-l2-perceptual-training-studies/6ABB8C1F32D88D53EA8D05A4565E76F6/core-reader) |
| 8 | **Speech recognition for pronunciation works only with sustained use and explicit feedback.** 15 studies, g = 0.69. Explicit feedback 0.86 vs indirect 0.50. Segments (0.82) gained more than rhythm and intonation (0.37). Short use: g = 0.07. | Modest, few studies | [ReCALL](https://www.cambridge.org/core/journals/recall/article/effectiveness-of-automatic-speech-recognition-in-eslefl-pronunciation-a-metaanalysis/A915444CF252B61D14961D2FE733822D) |
| 9 | **Prompts beat recasts.** Oral corrective feedback has significant, durable effects, and prompting the learner to self-correct beat simply giving the right form back. 15 classroom studies, 827 learners. | Good | [Lyster & Saito 2010](https://www.cambridge.org/core/product/4999EE1C8379B2BF026B148EAF373CA1) |
| 10 | **Teaching listening strategies works.** 45 studies, d = 0.69. | Good | [Listening strategy meta-analysis](https://experts.nau.edu/en/publications/the-effectiveness-of-second-language-listening-strategy-instructi/) |
| 11 | **Practise what you will be tested on.** Chatbot practice effects were about 2.5 times larger when practice and test used the same modality. In a grammar study, learners did best on the skill they practised, and a blocked-then-interleaved hybrid beat either alone. | Moderate | [Chatbot meta-analysis](https://research.dial.uclouvain.be/entities/publication/29791a54-111b-40eb-bacb-346494980619), [Suzuki & Sunada](https://www.cambridge.org/core/journals/studies-in-second-language-acquisition/article/dynamic-interplay-between-practice-type-and-practice-schedule-in-a-second-language/C01D682D82EDBD00AF29965FCA57BAF3) |
| 12 | **Conversational AI helps speaking and vocabulary, not comprehension.** Chatbots: 67 studies, g = 0.61 (vocabulary 0.92, comprehension not significant, delayed tests larger than immediate ones, adults 0.54). Dialogue-based systems: 16 studies, g = 0.61. A 51-study generative-AI review reports large effects but says most studies are short, self-reported and writing-heavy. | Promising, young field | [Chatbots](https://research.dial.uclouvain.be/entities/publication/29791a54-111b-40eb-bacb-346494980619), [Dialogue CALL](https://www.cambridge.org/core/product/31847710516602398819C5E594038E7B), [GenAI](https://communities.springernature.com/posts/can-generative-ai-really-improve-language-learning-what-51-studies-tell-us) |
| 13 | **Apps do help, but the evidence is weak.** 23 studies, g = 0.88 to 1.08, almost all at high risk of bias, only three with delayed tests. A 2026 Duolingo study (beginner French, about 60 per group) found similar gains for app-only, class-only and both; weekly minutes mostly did not predict gains. | Weak to moderate | [MALL meta-analysis](https://pmc.ncbi.nlm.nih.gov/articles/PMC9479751/), [Duolingo study](https://www.cambridge.org/core/product/68C0E7E296669798089C84CDC7F3BB9E/core-reader) |
| 14 | **Gamification is oversold.** A scoping review of 33 studies links it to engagement but warns of fatigue, fading engagement and little proof of long-term benefit. | Weak | [Scoping review](https://pmc.ncbi.nlm.nih.gov/articles/PMC11844052) |
| 15 | **Task-based teaching is less proven than claimed.** An early meta-analysis found d = 0.93. A stricter re-analysis kept 3 of 27 studies and found d = 0.26. | Contested | [Re-analysis](https://core.ac.uk/download/475152366.pdf) |
| 16 | **Stock phrases track speaking speed.** In 120 learner narratives, how often learners used formulaic sequences correlated with speed (r = 0.56) and fewer pauses (r = 0.36). Correlation only. | Weak | [PMC9501997](https://pmc.ncbi.nlm.nih.gov/articles/PMC9501997) |

*(Recalled, not re-checked this session: Plonsky & Oswald's L2 benchmarks, where d of 0.4 is small, 0.7 medium and 1.0 large, so many headline numbers above are medium at best; and the finding that explicit grammar instruction beats implicit on most measures, with a smaller edge on free-response tests.)*

## 2. What the app already does well

Measured against the evidence, these are right and should not be touched:

- **FSRS-4.5 scheduling** with a lapse tomorrow rule and a 365-day cap (finding 1, 3).
- **Interleaved daily mix** drawn only from finished lessons, after the unit is learned in blocks (finding 11).
- **Mistake re-ask round and Punti deboli** (finding 1: successful retrieval is what counts).
- **Explicit grammar notes plus a reference** and error correction exercises.
- **Dictation (207 `listen_transcribe`), minimal pairs (60), shadowing (14) and per-word speech feedback.**
- **A graded Biblioteca** of reading and listening with A1 to B2 and now C1 texts (finding 4, 5).
- **Writing "worth a second look" notes and a rewrite step**, and the **exam clock, test-out and readiness view** that tie practice to the real test (finding 11).
- **A gentle streak** rather than a punishing one (finding 14).

## 3. Where the app falls short of the evidence

1. **Speaking is only about 8% of exercises** (335 of 4,292: 224 `speak_respond`, 74 `roleplay`, 14 `speak_repeat`, 14 `shadow`, 9 `minimal_pair_say`), while recognition tasks (`listen_choose`, `flashcard`, `multiple_choice`, `grammar_note`) are about half. The oral paper is 60 of the 200 CELI 3 marks (30%), and finding 11 says practice has to match the test.
2. **Pronunciation training is thin and single-voice.** 60 minimal pairs, mostly one or two TTS voices. HVPT's benefit comes from many talkers and enough minutes (finding 7).
3. **Feedback shows the answer instead of prompting.** Finding 9 favours "there is an error in the verb, try again" before revealing the form.
4. **No check of what the learner can already read or hear.** Texts are leveled by label, not by how many of their words this learner knows (finding 4).
5. **No delayed re-test.** The app cannot tell whether last month's lessons stuck. Most weak evidence on apps is also about immediate tests (finding 13).
6. **Listening is taught as a skill to be tested, not a strategy to be learned** (finding 10).
7. **Reading volume is invisible.** Extensive reading pays off with hundreds of thousands of words over a year or more (finding 5), and the app does not count them.

## 4. Recommended improvements, in order

Effort: S = one small PR, M = one solid PR plus some content, L = several PRs or heavy content.

| Rank | Improvement | Evidence | Effort | What to build |
|---|---|---|---|---|
| 1 | **Coverage meter on every text and recording** | 4 | S to M | For each reading and listening text, compute the share of word forms the learner has met (course vocabulary, deck, dictionary frequency rank). Show "you know 96% of this", flag texts under about 95% as "stretch", and aim the daily recommendation at 96 to 98%. The dictionary and deck data already exist. |
| 2 | **Prompt-first feedback ladder** | 9 | S to M | After a wrong answer: first a hint naming the area ("tempo del verbo"), second try, then the answer. Use the same ladder in role-plays and `speak_respond`. Keep the "my answer was right" escape. |
| 3 | **Speaking share of the daily plan** | 11, 12 | M | Make Today include one speaking item (shadow, role-play or oral task) every day, and show a skill balance bar (SkillStats already has the data). Rebalance new content toward speak and type tasks. Target: 20% of exercises productive spoken or typed. |
| 4 | **Italian HVPT module** | 6, 7 | M to L | Ten minutes, identification format, at least 4 to 6 voices, for the hard contrasts: single vs double consonants (*pala/palla*, *caro/carro*), *gli/li*, *gn/n*, *sc/s*, hard vs soft *c* and *g*, open vs closed *e* and *o*. Needs the multi-voice pre-rendered audio already proposed. Plan for about 400 minutes in total, with progress shown, not an endless drill. |
| 5 | **Listening strategy cycle** | 10 | S | In exam-mode listening: predict from the questions, listen once, check, listen again, then show the transcript with the answer sentence highlighted. Log which step helped. |
| 6 | **Delayed retention probes and a C-test** | 5, 13 | M | Once a week, re-test 10 items first seen 3 to 6 weeks ago and report real retention. Add a short C-test (cloze with half-deleted words; the 2026 Duolingo study used one as its general proficiency measure) every four weeks as a cheap progress gauge between mock papers. |
| 7 | **Typed recall for hard cards** | 1, 2 | S | When a card has lapsed twice or the item is a phrase, switch the review from flip-and-rate to type-the-answer. Surface lapses as "leeches" with a mnemonic or example prompt. Apply the existing answer checker. |
| 8 | **Reading volume tracker and goal** | 5 | S | Count words read in Biblioteca, show a weekly and running total, and offer a modest goal. Add a "read it again, with sound" pass. |
| 9 | **Chunk and connector deck for the oral** | 16 | M content | About 150 high-use phrases (*a mio avviso*, *per quanto riguarda*, *non so se mi sono spiegato*) with audio, used in role-plays and the mock oral, scored by whether the learner uses them. |
| 10 | **FSRS upgrade path** | 3 | M | Keep FSRS-4.5 for now. Offer a desired-retention setting (0.85 to 0.92) and, after about 1,000 reviews, fit personal weights. FSRS-6 is the current version in the benchmark. Gains in actual learning outcomes are unproven, so this is tuning, not a revolution. |
| 11 | **AI conversation, only as planned** | 11, 12 | L | The existing proposal (scripted engine, optional AI layers) fits the evidence. Keep AI optional and speaking-only, and show the transcript for correction. Evidence says prompts, matched practice and delayed tests matter more than the technology. |

## 5. What the evidence says not to do

- **Heavy gamification** (leagues, points, loss-aversion streaks). Little proof of learning gains, real risk of fatigue (finding 14).
- **Rebuilding the course around tasks.** The best-known TBLT result fell from 0.93 to 0.26 under scrutiny (finding 15). Keep tasks for speaking and writing.
- **Making AI the core.** The studies are young and short. Comprehension showed no gain (finding 12).
- **Judging progress by minutes spent.** Weekly minutes mostly did not predict gains (finding 13).
- **Pronunciation scoring by rhythm and intonation.** Speech recognition helps segments more than suprasegmentals (finding 8), and short use did nothing.

## 6. Open questions and a possible second round

- Whether to treat the learner as an English speaker. Italian is easier for Romance-language speakers, who scored higher on communicative competence in the Duolingo study.
- Evidence on **written corrective feedback**, **sleep and session spacing**, **motivation and self-efficacy** and **learner errors specific to English speakers learning Italian** were not covered here.
- A full read of the key papers (rather than abstracts), starting with Hamada 2020, the 2025 HVPT meta-analysis and Lyster & Saito 2010, before any number is quoted in the app or in a release note.

## 7. Second round: motivation, written feedback, sleep, Italian learner errors

| Finding | Strength | Source | What it means for the app |
|---|---|---|---|
| **Autonomous motivation tracks achievement, pressure does not.** Intrinsic and identified motivation correlate with L2 achievement (r = .26 and .16, combined .23). Introjected and external pressure show none (r = -.03), and controlled motivation goes with more anxiety (r = .16). | Correlational, multilevel meta-analysis | [SDT and language learning](https://pure.ewha.ac.kr/en/publications/self-determination-theory-and-language-learning-a-multilevel-meta/) | Keep choice and a gentle streak. Avoid guilt, loss-aversion and leaderboards. Offer a choice of daily plan items rather than a fixed gauntlet. |
| **Written feedback: no single best method.** A 2024 review of 50 classroom studies calls the evidence on explicit vs implicit and focused vs unfocused feedback "inconclusive" and recommends flexible use. Focused feedback on three or four error types is a viable option, especially for lower levels. | Review, not a meta-analysis | [Language Teaching 2024](https://cambridge.org/core/product/928D49660B199C493E3ED93B2EC043C6/core-reader) | The writing checker should point at a few error types at a time rather than marking everything. |
| **Sleep helps new words settle, but weak learning does not.** After only 5 exposures, new words did not integrate overnight; with 10 to 20 they did. Going to bed immediately after learning did not help. Small lab study with invented words. | Weak for apps | [PMC6502395](https://pmc.ncbi.nlm.nih.gov/articles/PMC6502395) | Support spaced review and enough exposures per word. Do not prescribe study times. |
| **AI is worse than people at spotting Italian learner errors.** Four large language models were less accurate than human annotators at finding article, preposition and ending errors in B1 learner texts (11 texts, 47 errors). Articles, prepositions and noun and verb endings are the frequent trouble areas. | Small study | [CLiC-it 2024](https://aclanthology.org/2024.clicit-1.44.pdf) | Keep any AI writing feedback optional and labelled as a suggestion. Weight the offline checker toward articles, prepositions and endings. |

### What was built from the review (PR #45)

- **Coverage meter and daily texts.** Each unfinished library lesson shows "you know about N% of the words". A word counts as known if it appeared in a finished lesson or in A1 and A2, or if its lemma is among the commonest 1,500 (3,000 once B2 work starts, 6,000 for C1), using the dictionary's frequency ranks. Today suggests one reading and one listening text nearest 97%.
- **Hint and second try** for wrong typed answers (not in timed papers or test-out checks). A right second try counts as "almost".
- **Parla**, a daily five-item speaking round, and **Ripasso a distanza**, which re-asks questions first answered three or more weeks ago.
- **Progress**: words read and heard, and accuracy on questions answered again three or more weeks later.
- **Faster** button (1.25x) on listening exercises.
- **Two new units**: *Formule per parlare* (CELI 3, oral phrases and connectors) and *Allenare l'orecchio* (A2, single and double consonants, gn and gli).
- What's new note and README updated.

Quality checks: unit tests for every new rule, content validator and Italian lint on the new units, CI build. Not tested on a phone.

### Also built in the follow-up

- **Several voices for sound training.** Kokoro has only two Italian voices, so the voice-pack script now renders four extra talkers as blends and speeds of those voices. A `listen_choose` exercise with `"talkers": 4` plays the next voice on every play. *Allenare l'orecchio* uses it in all four lessons. The audio only exists after the **Voice pack** workflow is run again; until then the phone's own voice reads these items.
- **C-test** (`celi-14`): three texts (B1, B2, C1) with the second half of every other word removed. Results count under grammar and vocabulary in Progress.
- **Target retention** in Settings (80 to 95%): scales review intervals. 90% is unchanged.

### Still open

- A dedicated C-test score history (today it only feeds the skill percentages).
- Review-card typed recall for hard cards: already covered by produce cards.
