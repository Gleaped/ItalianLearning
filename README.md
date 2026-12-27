# Italiano

A personal, offline Android app for learning Italian from **CEFR B1 to C1**, with remedial
**A2 refresher** units you can drop into at any time. Built for one learner (it asks your name on first run), sideloaded
and updated through [Obtainium](https://github.com/ImranR98/Obtainium).

- No accounts, no ads, no tracking. The only network use is the optional downloads in Settings (natural voices, an on-device speech model: Whisper or Parakeet) the news you open in Notizie, and a page you share or paste into Dal mondo; lessons need no connection. Parakeet TDT 0.6B v3 (NVIDIA, CC-BY-4.0) runs through sherpa-onnx (Apache 2.0).
- Kotlin · Jetpack Compose · Material 3 · Room · DataStore · minSdk 26 / target SDK 37.

## Features

- **La sessione di oggi** — one button at the top of Today runs the day in order: review (warm-up retrieval), the next lesson, Punti deboli, then Parla. A slim bar shows the step, with Skip and End; a finished step counts even if you close it.
  Each step in the plan shows its name, what it is in English and its minutes (`SessionStep.title`, `about`). A long task gets fewer
  cards around it rather than a longer day (`DayPlan.fit`); once a month *La tua voce* takes the place of Parla.
- **Navigation** — five tabs, one per kind of thing to do: *Oggi*, *Corso*, *Pratica*, *Ripasso* and *Progressi*.
  Settings is the gear and word lookup the magnifier in the top bar; *Grammatica* opens from the top of *Corso*.
  The Ripasso tab shows a quiet dot, not a count, when cards are waiting.
- **Settings** — a short menu of seven pages, each row saying how it is set now: *Tu e l'esame* (name, exam day),
  *Promemoria*, *Voci e audio* (recorded voices, speed, playback; the phone voice folded away), *Parlare* (microphone and
  recogniser), *Studio* (new cards, retention, core words, unlock all), *Aspetto* and *Dati e backup* (a backup carries settings too; the app keeps weekly safety copies in `copies/`).
- **Today** — calm layers, each with one job: the greeting and streak; *La sessione di oggi*, the one
  thing to do now; then *Suggeriti* (three picks for today, the rest behind "Show all") and *Il tuo percorso* (current level, exam
  countdown, a one-line estimate). What's new and the weekly recap show one at a time.
- **Course map** — levels A2R (Ripasso), B1, B2, C1 with units that unlock in order; "coming soon" units
  are shown but closed; refresher units are always open and linked from each unit ("Need a refresher?").
- **Lesson player** — one exercise at a time with a progress bar, feedback and explanation after each answer,
  and an end-of-lesson summary. Supports every exercise type in [`docs/lesson-format.md`](docs/lesson-format.md):
  grammar notes, flashcards, multiple choice, gap fill, conjugation tables, sentence building, translation
  (both directions), match pairs, error correction, listen & transcribe, listen & choose, reading,
  speak & repeat, speak & respond, role-play and free writing with a self-check.
- **I tuoi errori** — every wrong typed answer (gap fills, translations into Italian, error correction) is sorted by kind: article, preposition, ending, word order, spelling, missing or extra word, word choice. A slip put right on the second try counts too. Progress shows your profile over 30 days, and a round re-asks the questions where your commonest slip happened (Today → Suggeriti).
- **Why it was wrong** — after a wrong typed answer the app shows what you wrote with the wrong words marked, the
  closest right answer with the changed words in bold, and the reason: *"After “Penso che” the verb goes in the
  congiuntivo: “sia”, not “è”"*, *"“vai” is for tu. With io it is “vado”"*. It works offline for any answer, because the
  dictionary knows what every form of every word is (`domain/tutor/MistakeExplainer.kt`); nobody wrote the reasons one by
  one. Before the second try it only points at the problem and keeps the answer back. Coniuga explains wrong forms the same way.
- **Quaderno degli errori** — every such mistake is kept with its right sentence and its reason (Progressi → Errori), with
  the rules that caught you out more than once this month linked to their Grammatica page. In backups.
- **Listening strategy cycle** — when several questions share one recording (the Ascolto library, exam listening), the lesson first shows all the questions to read and predict (*Prima di ascoltare*), keeps the transcript hidden until the last question, then shows it with the sentence of each answer marked and a button to listen again while reading.
- **Progress in four tabs** — *So fare* (can-do, skills, words read and heard, vocabulary, what stays), *Errori*
  (error profile, weakest grammar topics), *Esame* (CELI 3 estimate by part, real papers, speaking and repertoire) and
  *Testi* (your texts, the Diario, Il tuo italiano cresce).
- **Cosa so fare** — at the top of Progress → So fare, each finished unit's objective becomes a can-do statement ("You can greet people…"), newest first, with the next one to aim for.
- **Orecchio** — high-variability sound training (Pratica): hear a word in one of six voices and pick which of a minimal pair it was (*pala / palla*, *sogno / sono*, *parlo / parlò*). 11 contrasts, 49 pairs (`assets/sounds/pairs.json`), weaker contrasts come up more, minutes counted toward the 400 the studies used. The voice pack renders every word in all six voices.
- **Say it instead** — translations into Italian, transformations, *fix the mistake* and gap fills can be answered
  aloud: tap *🎤 Say it instead* once and the microphone stays ready on those exercises while the app is open. What is
  heard is checked by the same rules as typing; for a gap, read the whole sentence and the missing word is picked out.
- **Answer checking** — case, extra spaces, final punctuation, commas and apostrophe style are forgiven, and so are
  other ways to write the same answer: with or without the subject pronoun ("io ero"), *ad / a*, *tra / fra*, common
  synonyms and movable time words in translations, English contractions. A missing or wrong accent or apostrophe
  ("un amica") counts as **almost** rather than wrong. Dictations stay word for word.
- **Biblioteca (exam track)** — long reading texts (about 280 words) and long listening texts (150 to 200 words) with exam-style questions, for extensive practice.
- **Real practice papers** — enter your points for each part of a past paper you did on paper (Progress, "Prove ufficiali") and see them against the pass marks (84/140 written, 33/60 oral, 117/200 overall).
- **Test out of a module** — on the course map, a 20-question check from across a module; 85% marks its lessons as known (and puts its words in the review deck). Advice, never a lock.
- **Listening & speaking** — Italian text-to-speech (`it-IT`) for listening exercises, role-play lines and a
  speaker button next to Italian text; speech recognition (`it-IT`, offline preferred) for speaking exercises.
  The microphone permission is asked the first time you tap the mic. If you decline, or the device has no
  recogniser, you can always **type instead** or **skip**.
- **Review** — spaced repetition (FSRS with Again / Hard / Good / Easy; a word forgotten after months comes back tomorrow, then carries on from part of its old interval instead of from zero) over unit vocabulary and lesson
  flashcards, with a daily limit for new cards.
  When more cards wait than a session shows, the weakest come first (easiest first only on the first three days after a
  break), and two in three places for new words go to the unit being studied (`domain/srs/ReviewLoad.kt`).
  After the session Oggi offers more cards for a spare moment (*Due minuti liberi?*): in a simulated year 40 cards a day
  instead of 25 mean about 950 words known instead of 650.
  *Dillo in italiano* cards take a spoken answer: tap the microphone and say the word (the recogniser checks it, also
  inside a longer phrase), or type it, or just think it and reveal.
  A word that holds changes its question (`domain/srs/CardFaces.kt`): read, then only heard, then, for the 3,000 commonest
  words without a card for the other direction, missing from a sentence in the form it needs. The sentence with the answer
  changes too: the card's own and those of finished lessons take turns (`domain/srs/MetSentences.kt`).
- **Le parole di oggi** — from 17:00, when the day's session is done, Oggi offers up to eight words met or missed today, asked once
  more from the English (`domain/practice/EveningWords.kt`). No review date changes. With *Quiet once I've practised* off, an
  evening reminder asks three of them.
- **La tua memoria** — every time a card comes back, the app notes how long it had been and whether it was still known
  (`domain/srs/MemoryCurve.kt`, memory.txt, in backups). After 120 such answers over two weeks the scheduler's pace moves
  half the way to what they show (0.5 to 1.8 of the usual growth), then watches again. In a simulated year this keeps recall
  at the chosen 90% for people who forget twice as fast or remember twice as long, where the fixed pace gave 84% and 95%.
  *Follow my memory* in Settings, Studio, turns it off.
- **The word that was missing** — an English word in the diary or a writing task ("Devo [to lend] la macchina") is answered with the
  Italian one, and one tap adds it to Ripasso (`domain/writing/MissingWords.kt`).
- **Words in use** — the dictionary forms of what the learner says and writes are counted once a day (`domain/words/ActiveWords.kt`,
  words.txt, in backups). *Una frase tua* takes known words that have never come out and asks for one true sentence with each;
  Progressi shows how many words are used beside how many are known.
- **Reminders** — as many as you like, each with its own time and days of the week, individually switchable,
  plus a global pause. Friendly, varied copy (a short Italian phrase plus English, never guilt-tripping).
  If you haven't opened the app for 2+ days, reminders drop to at most one a day until you come back.
  Reminders rotate between a **grammar tip with a quick challenge** (two in three; title = rule, body = tip
  and example, button *Prova la sfida* opens a one-card challenge), **vocabulary review** when cards are due,
  and the **next lesson**. Tips come from units you have started (plus refreshers you opened) and none repeats
  until the others have been shown. Each kind can be switched off in Settings. Every unit page lists its
  grammar tips with their challenges.
- **Grammatica** — a rules reference (Corso → Grammatica): sections and topics (level, one-line summary) with a
  filter field; each topic has the explanation, compact charts (e.g. every passato prossimo form), examples with
  audio, common mistakes and links to the units that practise it. Grammar notes in lessons show a quiet
  *Vedi la regola* link to the matching topic. Content: `assets/grammar/reference.json`
  ([format](docs/reference-and-dictionary-format.md)).
- **Mettiti alla prova** — at the end of every Grammatica topic: six questions on that rule, drawn from the units that
  practise it (lessons done or not), the units taking turns. Recalling a rule straight after reading it fixes it far
  better than reading again; a miss opens a weak spot like any practice round.
- **Exam countdown and readiness** — set the day of your CELI 3 exam in Settings and Today shows the days left, the
  lessons a week that finish B2 in time, and a rough score per exam part against the official pass marks (84/140
  written, 33/60 oral, 117/200 overall). Progress shows the estimate part by part.
- **Flag an exercise** — *Segnala* on any exercise saves it, with a note, to a list in Settings that can be sent on so
  the content can be corrected. *Ask for feedback* on a saved text shares it with a request for corrections and exam-style scores.
- **Writing check and second draft** — after a writing exercise, and on any saved text, *Da rivedere* lists what an
  offline check found: unknown words and missing accents (against the dictionary), grammar slips between neighbouring
  words (*la problema*, *ho andato*, *voglio vado*, *penso che è*…; `GrammarScan`, held to zero false alarms on the course's own
  texts by `WritingCorpusTest`), mixed formal and informal address, repeated words, very long or short sentences and
  few linking words. It is a list of things to look at, not a mark. *Rewrite* keeps the first text and saves a second draft.
  The list is focused: three points first (usage before spelling, register and style; the same note on several words
  becomes one), with the rest one tap away, because a few points at a time get acted on.
- **Prova orale** — from Today or Progress: three exam-style speaking tasks, each with preparation time, then the phone
  records your answer, you listen back, read a model answer and score yourself on the four oral criteria. Recordings
  are deleted when you leave; your scores and their averages are kept under Progress.
- **Core words** — a few nouns, verbs, adjectives and adverbs a day (Settings, 5 by default, 0 = off) from the dictionary's
  frequency list join the review deck, starting from words you probably know and skipping what the course teaches.
  Every word on a card, up to rank 6,000, has a short meaning and an everyday sentence written by hand
  (`practice/core_words.json`, about 5,300 words); a word without an entry was left out on purpose.
- **Pratica** — for after today's session, "Quando ne hai voglia": a few doors, *Parlare*, *Leggere e ascoltare*,
  *I tuoi errori*, *Allenamento* (the mixed round and every single-skill drill), *Scrivere*, and *Esame* from B1 or
  once an exam date is set. Each opens with one recommended round, then its list. Diario, Ricostruisci, Scioltezza,
  Connettivi and Collocazioni start at the learner's own level.
- **Simulated papers marked like the CELI** — each task carries its real marks (A.1 three an answer, B twenty a
  text, C.2 two a sentence) and each part is turned into the exam's points (`domain/progress/MockMarks.kt`,
  `mocks.txt`, in backups). The estimate uses the latest mark of each part and your own scores from a full *Esame orale*.
- **One more question**: after a spoken answer in a lesson, a question about what was said (`domain/practice/FollowUp.kt`): the
  reason, an example, the ending or the other side. Never marked, and not on timed papers.
- **Racconta il testo** — after a reading from B1 up, tell it back for about a minute, listen to yourself and compare
  with the text. Recorded on the phone only, deleted on leaving, never scored.
- **Grammar cards ask a new sentence** — after the first time, a grammar card in Ripasso takes another question from
  the lesson that teaches its rule (`domain/practice/FreshChallenge.kt`).
- **One reason at a time** — the answer panel shows the verdict, the right sentence and one reason; *Perché?* or
  *Altro* opens the other reasons, the explanation and the rule. In A1 and A2 each Italian instruction has its
  English beneath (`domain/lesson/InstructionHelp.kt`); from B1 the Italian stands alone.
- **Scioltezza** — in Pratica → Parlare: tell the same story (a Diario question at your level) three times, in 2:00,
  1:30 and 1:00, the 4/3/2 fluency technique. Each round is measured offline from the microphone level alone: how much
  of the time you were speaking and how many long pauses (1.5 s or more) broke it up, so you see fluency grow within
  minutes. Only the numbers are kept (`fluency.txt`, in backups); you can listen to your last round before leaving.
- **Fai tu le domande** — in Pratica → Parlare, and once in eight sessions: fourteen people to get to know, and nobody asks
  for you. Six things to find out about each, in your own questions; the person answers, asks back, and says so when they did
  not follow. A tap on an open line shows a question for it. `domain/conversation/Asking.kt`, `assets/practice/people.json`.
- **Dillo con altre parole** — in Pratica → Parlare, and in the plan by turns with *Reagisci al volo*: a word in English, to be
  described in Italian until Chiara or Marco guesses it. What is said adds up over the turns; half a description gets a wrong
  guess, no clue gets a question. `domain/conversation/Describing.kt`, 125 words in `assets/practice/describe.txt`.
- **Quattro chiacchiere** — in Pratica → Parlare, optional: free talk about eleven subjects with Giulia or Marco, played by Gemma 4
  (E2B or E4B, fetched on request from Hugging Face) through LiteRT-LM, on the phone and offline. The app keeps the reins: the
  opening, spare questions, "come si dice", "puoi ripetere", "sei una persona vera?" and all corrections are its own, and the
  model's lines are tidied before they are spoken. *Prova generale* rehearses a talk that lies ahead: eight ready ones, or one
  the learner describes. `domain/partner/FreeTalk.kt`, `speech/PartnerEngine.kt`.
- **Fai da interprete** — in Pratica → Parlare and in the plan: Sam speaks only English, the other person only Italian, and the
  learner speaks for both. Heard Italian becomes one of three English meanings; Sam's lines are said in Italian in any words, and
  the app checks that every point came across, adding them up over the tries. `domain/conversation/Interpreting.kt`, 16 scenes
  from A2 to C1 in `assets/practice/interpreter.txt`.
- **In compagnia** — in Pratica → Parlare and in the plan: two Italians talk to each other, each in their own voice, and the learner
  listens, answers when one turns to them, and once in every scene breaks in with something only they know. Three questions
  afterwards. `domain/conversation/Company.kt`, twelve scenes from A2 to C1 in `assets/practice/company.txt`.
- **Passaparola** — in Pratica → Parlare and in the plan: a voice message, and somebody who wants to know what it said. The learner
  tells it, what is missing is asked for, and "ho perso il treno" taken over as it was gets "ha perso". `domain/conversation/Retelling.kt`,
  fourteen messages from A2 to C1 in `assets/practice/messages.txt`.
- **Pronto?** — in Pratica → Parlare and in the plan: the phone rings, 14 callers from A1 to C1, nothing to read. Whatever the learner
  answers moves the call on, and what the caller says to it depends on the answer; three questions afterwards check what was
  understood. Switched on by the learner, one call a day comes as a notification between ten and eight.
  `domain/conversation/Calls.kt`, `assets/practice/calls.txt`, `ReminderScheduler.scheduleCall`.
- **Non sono d'accordo** — in Pratica → Parlare and in the plan: somebody holds an opinion and the learner the other one. The
  app hears how an argument is made (a reason, an example, "è vero, ma…", a proposal), answers the likely arguments, and asks for
  what is still missing. `domain/conversation/Arguing.kt`, 16 opinions from A2 to C1 in `assets/practice/opinions.txt`.
- **A raffica** — in Pratica → Parlare and in the plan: eight sentences, one change (ieri, penso che, te lo do, se avessi), hands-free.
  The sentence, the learner's version, the right one, and on; a slip is said again and comes back at the end. A pattern returns
  when due. `domain/practice/Rapid.kt`, `assets/practice/rapid.txt`.
- **La tua mossa** — in Pratica → Parlare and in the plan: the phrases that steer a talk. The screen names a move (agree, disagree,
  buy time, ask what was meant, check, say no, break in, change the subject, take your leave, keep them talking), somebody
  speaks, and the learner makes it. `domain/practice/Moves.kt`, 80 lines in `assets/practice/moves.txt`.
- **Reagisci al volo** — in Pratica → Parlare: somebody tells you something (a stolen bike, a new job, an apology) and the
  microphone opens for your reaction. The app listens for the usual phrases (`domain/practice/Reactions.kt`), says so when one
  belongs to another kind of news, and asks you when it does not know yours. Lines in `assets/practice/reactions.txt`.
- **Dal vivo** — in Pratica → Leggere e ascoltare, and in turn with the daily drills: short talks as one overhears them, with
  the reductions of speech (*c'ho*, *'sta*, *aspè*), one question, then the words and what there was to hear. The phone puts the
  recordings into their place itself (`domain/speech/LiveSound.kt`): a phone line, a bar full of the app's other voices, a
  station hall, traffic, a noisy table. Five steps (`domain/practice/LiveListening.kt`) make it faster and louder, with people
  talking over one another, as pieces are understood at the first hearing. Texts in `assets/practice/dalvivo.txt`.
- **Dal mondo** — in Pratica → Leggere e ascoltare: any Italian from outside, pasted, opened from a file (.txt, .srt, .vtt) or
  shared from another app (*Leggi in Italiano* in the share sheet; *Cerca in Italiano* in the menu of a selection looks up a
  word). A shared address is fetched by the phone itself and its paragraphs taken out (`domain/reading/OutsideText.kt`); nothing
  is sent anywhere else. It shows the share of known words, the new words worth knowing first, and short pages to read or hear.
  Texts are kept in `outside.json` and in backups; pages read count in Progressi.
- **A tavola** — in Pratica → Leggere e ascoltare: twelve meals with the same six people, each always with the same voice, talking
  across one another at a table (`assets/practice/tavolata.txt`, `domain/practice/TableTalk.kt`; mixed like Dal vivo). Questions on
  who said what and what was meant, the words with their speakers, and at the end somebody asks the learner something.
- **Radiodramma** — in Pratica → Leggere e ascoltare: "La valigia sbagliata" (B1, twelve episodes) and "Il quadro che non c'era" (B2, eight), for the ear alone
  (`assets/practice/radiodramma.txt`, `domain/practice/RadioDrama.kt`; built and mixed like A tavola). A recap in Italian, the
  episode in its place (station, phone, workshop), questions, the text, and a question for the learner. Titles to come stay hidden.
- **Vocali** — in Pratica → Leggere e ascoltare: sixteen rambling voice messages (`assets/practice/vocali.txt`,
  `domain/practice/VoiceNotes.kt`), played at 1, 1.5 or 2 times the speed; three questions on what is wanted, the words, two replies.
- **Parole piccole** — in Pratica → Leggere e ascoltare, and in turn with the daily drills: a sentence is heard, its run of
  articles, prepositions, pronouns and auxiliaries is left open, and only that is written (*gliel'ho*, *ce n'è*, *con i*). A
  spelling that sounds the same (*lo* for *l'ho*) counts as heard. Five speeds. Its own sentences are in
  `assets/practice/piccole.txt`; the others are made from the core words' sentences (`domain/practice/SmallWords.kt`).
  From B1 on, three of a round are said by real people: `assets/practice/voci.txt`, clips in `assets/voices/real`, made by
  `tools/audio/real_voices.py` from [FLEURS](https://huggingface.co/datasets/google/fleurs) (Google, CC BY 4.0; pauses cut,
  loudness evened out).
- **Come dicono davvero** — in Pratica → Leggere e ascoltare, and from B1 in turn with the daily drills: more than two hundred sentences
  as friends say or write them (*mi sa che*, *daje*, *al verde*, *cmq*), heard first; the learner says what the odd part means and reads where
  it is at home and whether to copy it (`assets/practice/parlato.txt`, `domain/practice/SpokenItalian.kt`).
- **Notizie** — in Pratica → Leggere e ascoltare: the bulletin *Notizie in lingua facile* of RSI, the Swiss public radio, Monday to
  Friday, heard first (tick what it was about), then read; its hourly *Notiziario* at full speed, which the on-device recogniser
  writes down; and the headlines of ANSA and Il Post, sorted by how many of their words
  the learner knows, which open in Dal mondo. Everything comes from the publishers' own pages to the phone when the screen is
  opened (`domain/reading/News.kt`, `data/reading/NewsRepository.kt`); the app keeps the last twelve bulletins for reading offline.
- **Prova d'orecchio** — in Pratica → Leggere e ascoltare, and from B1 once a month in the day's plan: six sentences by real
  people (three women, three men, at 1, 1.2 and 1.4 times their pace), heard twice at most and written down. The result is the
  share of words caught, kept by month in Progressi → *Il tuo orecchio*. Its 72 sentences (`assets/practice/orecchio.txt`) are used
  nowhere else (`domain/practice/EarTest.kt`).
- **Cartelli e bollette** — in Pratica → Leggere e ascoltare, and in turn with the daily drills: 34 signs, tickets, labels, bills and
  letters from A1 to C1, each with two things to find in it and its office words explained (`assets/practice/scritte.txt`,
  `domain/practice/WrittenItaly.kt`).
- **Che c'è scritto?** — in Pratica → Leggere e ascoltare, and under Share on any picture: the writing in a photo or a screenshot as
  text, with the unknown words marked, to look up, hear or keep in Dal mondo. Read on the phone by the two small
  [PP-OCRv5](https://github.com/PaddlePaddle/PaddleOCR) networks (Apache 2.0; 6.5 MB in `assets/eyes`, made by
  `tools/eyes/shrink_models.py`) on the ONNX Runtime that sherpa-onnx brings. Finding the lines, straightening them and putting them
  back in reading order, columns and menus included, is `domain/vision/PageReader.kt`.
- **Che hanno detto?** — in Pratica → Leggere e ascoltare, and under the app's icon: the speech recogniser on what is said nearby
  (television, radio, an announcement), as text with the unknown words marked, to look up, hear slowly or keep in Dal mondo.
  *Sottotitoli* writes along without stopping, a few seconds behind (`ui/reading/SubtitlesScreen.kt`; `domain/speech/LivePieces.kt`
  cuts the sound at its pauses for the on-device recogniser).
  A voice message shared from a chat, or any recording, is written down by the on-device recogniser and can be heard slowly.
  Only the words are kept, never the sound (`ui/reading/OverheardScreen.kt`).
- **Italiano vero** — in Pratica → Leggere e ascoltare: podcasts, radio, series and novels read aloud, from A1 to C1, with what the
  ear will meet in each and how to use it (`assets/practice/vero.txt`). It opens the site or app; back in the app, the learner says
  how long and how much was followed. `domain/practice/RealItalian.kt` counts the hours (shown in Progressi) and chooses the next
  ones: the same voice while it still teaches, a level up when it was easy, one down when it was lost.
- **Ricostruisci** — in Pratica → Leggere e ascoltare, a dictogloss: hear a short stretch (18 to 45 words) of a reading
  passage at your level twice, without the text, then write it back as fully as you can. The original then shows the
  words that didn't come back in bold, with the share of key words recalled. Rebuilding a text makes you notice the
  small words and endings that listening alone lets slip.
- **La tua vita in italiano** — on Oggi and in Progressi: 28 moments from A1 to C1 (the usual coffee, signing for a flat,
  a speech in front of everybody). Each has its story, three lines to have ready, the lessons it needs, a scene to
  rehearse it in and a task for real life (`assets/life/moments.json`, written by `tools/authoring/vita.py`).
- **Le tue storie** — in Pratica → Parlare: 16 stories about yourself that people always ask for. Write one with
  help, check it, then tell it aloud with keywords, with a thread and at last with nothing, at growing intervals
  (`assets/life/stories.json`, `tools/authoring/storie.py`).
- **Una lettera dal futuro** — in La tua vita in italiano: the learner, a few years on, writes about the life they have
  now. Each part is in English until its moment is within reach, and in Italian from then on.
- **A questo ritmo** — also there: the month in which each level ends at the pace of the last four weeks (`Pace`).
- **Tra te e te** — in Pratica → Parlare: two minutes of thinking in Italian about what is around you, in ten everyday
  places (`assets/life/pensieri.json`, `tools/authoring/pensieri.py`).
- **La posta** — eight people write to you (Pratica → Scrivere, and a line on Oggi), one message a day at most, from A1 to
  C1. You answer, the app wonders about questions you may have missed, checks the Italian, and they write back
  (`assets/life/posta.json`, `tools/authoring/posta.py`).
- **A due** — in Pratica → Parlare: five games for the learner and an Italian beside them, one phone between the two,
  with a page in Italian for the guest and a sentence to keep at the end (`assets/life/adue.json`, `tools/authoring/adue.py`).
- **Mossa in busta** — a second serial story after La chiave di ottone: twelve episodes from B1 to C1
  (`lib-r-mossa-*`, `tools/authoring/mossa.py`).
- **Vivere in Italia** — four units (`viv-a2`, `viv-b1`, `viv-b2`, `viv-c1`, 22 lessons) on daily life and shared
  culture: documents, rubbish, contracts, bills, doctors, interviews, then football images, Sanremo, the maturità,
  jokes, films, quotations, headlines and slang (`tools/authoring/vivere/`).
- **Volersi bene, Le cose difficili da dire** — two units (`cuo-b1`, `cuo-b2`, ten lessons) for the people closest to you:
  affection, missing somebody, going out, children, celebrations, condolences, comfort, apologies, saying no.
- **Soldi, lavoro, uffici** — unit `sol-b2`, five lessons on the papers of an Italian life: a payslip, working for
  yourself, buying a home, a bump with the car, a fine that isn't yours.
- **Ci scriviamo!** — unit `chat-b1`, four lessons on Italian in chat: short forms, groups, voice messages, tone.
- **Restiamo in italiano** — unit `res-b1`, three lessons on staying in Italian: when they answer in English, when you
  want to be corrected, when you have lost the thread.
- **Six conversations to go with them** — a first date, lunch with your partner's family, the mechanic, a bump with the
  car, a flat for sale, a wrong fine (`tools/authoring/scenari.py`), each with a second version for the next visit.
- **Al bivio** — in Pratica → Leggere e ascoltare: six stories (A1 to C1) in which the reader decides what happens
  next, with thirty endings (`assets/life/bivi.json`, `tools/authoring/bivi.py`).
- **Ai fornelli** — in Pratica → Leggere e ascoltare: eight dishes (A1 to B2) that the learner really cooks while a cook
  says each step in Italian, with a shopping list, timers and the screen kept on (`assets/life/fornelli.json`,
  `tools/authoring/fornelli.py`).
- **Come si dice…?** — in Pratica → Parlare, in the dictionary and behind the app icon: a whole English sentence finds
  its nearest Italian among 100,000 (the course's own and Tatoeba's, CC BY), offline. What you keep comes back in
  Ripasso, English first; what you did not find waits in a list (`assets/life/sentences.bin`,
  `tools/dictionary/sentences.py`).
- **Prompt first in the Palestra** — in Trappole (write), Pronomi, Preposizioni and Dare del Lei a wrong answer
  first gets a hint ("one word, starts with “d”") and one more try; only then is the answer shown. Right on the
  second try isn't counted as right first time, and the item still comes back soon.
- **Ripassa tutto** — when Palestra items are due again, Pratica offers one button that runs the drills with the most
  due one after another (up to four), each round taking its due items first, and ends back on Pratica. It
  doesn't count as the day's session and isn't offered while that session is running.
- **Palestra memory** — Preposizioni, Connettivi, Collocazioni and Dare del Lei remember every answer, like Trappole:
  a missed item comes back the next day, a right one after 1, 3, 7, 21 and 60 days. Rounds take what is due first,
  the hub shows "N to revisit today" on each drill, and today's session picks the drill with the most items due.
- **Dare del Lei** — 68 sentences to turn from *tu* into the formal *Lei* and back: verb endings, the formal
  imperative (*si sieda*, *mi dica*), *ti* → *La* / *Le*, *tuo* → *Suo*, and formal-letter phrases (Palestra).
- **Connettivi** — 60 gap sentences on the connectors that B2–C1 writing and the CELI mark: *sebbene*, *purché*,
  *affinché*, *anzi*, *eppure*, *a meno che*, *né… né*; pick the one that fits and see its meaning and mood (Palestra).
- **Collocazioni** — 238 verb + noun pairs that Italians say one way: *fare una passeggiata*, *dare un'occhiata*,
  *prendere una decisione*, *avere fretta*, *tenere conto*, *mettere in dubbio*; pick the verb (Pratica).
- **Famiglie di parole** — 161 gaps for a member of a word family, from A2 (*pizza, pizzeria, pizzaiolo*) to C1
  (*decidere, deciso, decisivo*); a word chosen right twice is written the next time, as in the CELI (Pratica).
- **Coniuga** — an endless verb drill built from the dictionary's conjugation tables: ten forms a round from the commonest
  verbs, in the tenses you choose; the ones missed come round again.
- **Il tuo repertorio** — 106 fluency phrases (opinions, agreeing and disagreeing, hedges, connectors, repair
  phrases such as *non so se mi spiego*) from A2 to C1. Each role-play suggests three to try (*Prova a usare*) and
  ticks them off when you say them; writing checks count them too. Progress shows them by function, and a phrase
  used on three different days counts as yours.
- **In cammino** — a hands-free round for a walk or the commute (Pratica): the phone says an English
  cue, pauses while you say the Italian aloud, then says the answer twice. Twelve deck words, each three times at
  growing gaps (graduated-interval recall), about five minutes, in the natural voices where a word has a recording.
  It goes on with the screen off, with pause and play on the lock screen and the earbuds. Extra practice; the review schedule is not changed.
- **Diario** — a question a day about your own life (Pratica, or Progress), at A2 to C1, each inviting
  one structure ("Com'era la tua vita dieci anni fa?" → imperfetto). Three sentences, then the offline writing check;
  past days to reread, and entries kept in *I miei testi*.
- **Il tuo italiano cresce** — what your own texts show (Progress → Testi): words per sentence, word variety,
  connectors per 100 words and nine structures (passato prossimo to periodo ipotetico, relativi, pronomi combinati),
  your first texts against your latest, month by month, and the date each structure or connector first appeared.
  Structures are found by their forms, so the counts are close rather than exact.
- **Radio** — the listening recordings of lessons you have finished, fifteen at a time, back to back at natural speed
  in the natural voices, with no questions (Pratica). Text hidden unless you ask; *Slower*, *Again*, *Skip*. It goes on with the screen off.
- **Pictures for the photo tasks** — the oral papers and simulations show a scene to describe (`assets/scenes`), drawn by
  `tools/art/scenes.py` and rendered with `tools/art/render.js`. The written description stays folded, and TalkBack reads it.
  *Guarda e racconta* (A2, B1, B2) teaches how to describe, guess and comment on them, step by step.
- **Adesso dillo a voce** — after a writing task, say the same thing aloud without reading it out, listen back and
  compare with your text. After a listening lesson, *Racconta quello che hai sentito* does the same. Optional, never scored, and not offered on a timed paper.
- **Leggi quello che hai detto** — after the oral exam, a speaking task or retelling a text, the phone writes your
  recording down and names the linking words, the structures and up to three sure slips. Works offline, with Whisper or
  Parakeet installed (Settings, Parlare).
- **Registra e confronta** — after a *speak & repeat*, shadowing or say-the-word item, record yourself and play the
  model and your take side by side, to hear what the recogniser can't judge: double consonants, vowel length, melody.
- **Il tuo vocabolario** — in Progress: how many of the 8,000 commonest Italian words you have met in the course,
  thousand by thousand (dictionary frequency ranks, one per lemma), how many deck words are safely yours (kept three
  weeks or more), and rough vocabulary sizes for each CEFR level as markers.
- **New words marked** — reading passages tint the words you haven't met yet (same rule as the coverage meter: met in
  a lesson, or common enough for your stage), with a count; long-press one to look it up or save it. Switch it off
  with the *Mark new words* chip.
- **Leggi e ascolta** — a chip on every reading passage: the passage is read aloud one sentence at a time while the
  sentence being heard is highlighted and the rest waits dimmed. You set the pace (*Avanti*, *Ancora*, *Indietro*,
  *Lento*); reading while listening links spelling to sound and helps you hear where words begin and end. The voice
  pack renders each sentence too, so the natural voices read it once the pack is re-rendered.
- **Exam-style role-plays** — four more conversation scenes: *All'esame orale: parlare di sé* (the CELI 3 oral
  warm-up with the examiner), *Un amico sotto stress* (advice with *se fossi in te*), *Organizzare una cena tra amici*
  and *Un'intervista alla radio sul turismo* (C1: position, example, concession, conclusion).
- **Trappole** — 211 traps English speakers fall into: false friends (*attualmente*, *libreria*), English-shaped
  sayings (*ho fame*, *fare una foto*), prepositions, gender and auxiliaries. New ones are a choice between two
  sentences; once avoided twice you write the sentence yourself, and misses come back the next day (Pratica).
- **Numeri al volo** — numbers, prices, times (*le tre meno un quarto*, *alle diciassette e trenta*), dates, years and
  phone numbers read out, typed as digits. Three levels, optional full speed, endless (Pratica).
- **Pronomi** — endless sentences to rewrite with pronouns: *lo*, *gli*, *ne*; *me lo*, *glielo*; the past with
  agreement (*gliel'ha data*); on the infinitive and the imperative (*vuole darglielo*, *dammelo!*) (Pratica).
- **Preposizioni** — 102 gap sentences on which preposition Italian takes (*a Milano*, *in Spagna*, *dal medico*,
  *cominciare a*, *finire di*, *dalle 9 alle 13*), each with its rule, plus endless joined forms (*degli*, *sull'*, *nello*)
  (Pratica).
- **Gentler streak** — one missed day a week is forgiven as a rest day. Long-press the app icon for shortcuts to
  review, the next lesson and the dictionary.
- **Home-screen widget** — *Italiano · Oggi*: what today's plan holds, or tomorrow's once it is done (never a scary count), with
  one tap to start today's practice or open review. It refreshes when you leave the app and every half hour.
- **Dictionary** — the search icon in the top bar opens an offline Italian–English dictionary of about 133,000
  headwords: every Italian entry in the English and Italian Wiktionaries, including rare, technical, literary and
  regional words, idioms and set phrases (*in bocca al lupo*), proverbs, proper nouns and abbreviations. Type any
  form ("andò", "belle", "carte di credito") and see the lemma, part of speech, meaning and which form matched;
  open an entry for its pronunciation (IPA), usage labels, every sense with its examples, an Italian definition,
  example sentences with translations, synonyms and antonyms (tap one to open it), the idioms that contain the word,
  every form as collapsible tables (verbs grouped by mood) and its etymology. Recent lookups, a speaker button and a
  *Fonti* sheet with the data sources and licences. In lessons and challenges, **long-press any Italian word** for
  a quick lookup sheet. Data: `assets/dictionary/dictionary.db.gz` (read-only SQLite, gzipped; unpacked to
  no-backup storage on first use and after an update that changes `meta.version`, which `dictionary.version`
  beside it repeats); without it the app works and says the dictionary isn't installed.
  The sheet shows the sentence the word came from, and *Add to my deck with this sentence* keeps that sentence as
  the card's example, so words are reviewed in the context where they were first met.
- **Evidence-based practice (research review, 2026-12)** — based on a review of recent meta-analyses
  (`docs/language-learning-science-review.md`):
  - *Coverage meter and daily texts*: each unfinished library lesson shows how many of its words you already know,
    and Today suggests a reading and a listening text at about 97% known (the 95 to 98% range studies find workable).
  - *Hint and second try*: a wrong typed answer gets a hint (word count and first letter) and one more go before the
    answer is shown; a right second try counts as "almost".
  - *Parla*: a daily five-item speaking round from finished lessons.
  - *Ripasso a distanza*: asks questions first answered three or more weeks ago; Progress shows how many were still right.
  - *Words in*: Progress counts the words you read and hear, this week and in all.
  - *Allenare l'orecchio* (A2, `sp-s1`): sound-contrast listening where each item is voiced by several speakers (`talkers`, needs the voice pack rendered again).
  - *Recorded voices* (Settings → Voci e audio): voices rendered with Qwen3-TTS, designed from written descriptions or pinned to a reference clip (`tools/audio/voices.json`, `tools/audio/refs/`). The woman's voice (main lines: Chiara `a`, Velluto `g`, Vivace `i`) and the man's voice (second speaker: Marco `b`, Velluto `h`, Vivace `j`) are chosen separately; `voicepack.zip` holds `a`, `b` and the talkers `c` to `f`, every other voice is its own download. Run the **Voice pack** workflow with `preview` to hear new voices (with options to choose from), `full` to render every line. An installed voice is updated by fetching only its new lines (`PackPatch` reads the zip on the server piece by piece, so packs must stay stored, not compressed).
  - *C-test* (CELI 3, `celi-14`): three fill-in-the-halves texts to check your level every few weeks. Progressi →
    Abilità keeps each score by level (B1, B2, C1) with the change since last time, and offers a retake after four weeks.
  - *Target retention*: Settings → Studio, 80 to 95 percent; higher brings cards back sooner.
  - *Third simulation* (CELI 3, `celi-15`): a complete paper with the exam's own tasks and item counts (two cloze texts,
    seven rewrites, ten gaps by ear), marked part by part like the first two.
  - *Partners who remember you*: a scene you have finished before opens with a different greeting (`again` in the scene file).
  - *La tua voce nel tempo* (Progressi): the same question answered aloud every few weeks, first and latest side by side. Kept
    in the app's private files, never in a backup, deletable one by one.
  - *È passato un mese* (Oggi): four weeks after a C-test, one quiet card offers to do it again; *Non ora* hides
    it for two weeks. A recording comes back in the day's plan instead, and skipping it there does the same (`MonthlyLook`).
  - *Any word, anywhere*: long-press an Italian word on any screen to look it up; *Tutte le forme* opens the tables at the form
    you met, and a verb's page has *Allena questo verbo* (a round on its forms) and your own slips with it.
  - *Who is talking*: a line whose words show the speaker ("Mi chiamo Elisa", "sono arrivato", "Grazie, dottore") gets the
    matching voice (`domain/speech/SpeakerGender.kt`, mirrored in `render_pack.py`); every other line stays split evenly.
  - *Formule per parlare* (CELI 3, `celi-13`): phrases and connectors for the oral, with spoken practice.
  - *Conversazioni* (Pratica → Parlare): 18 spoken role-plays from A1 to C1. New: In farmacia (A1), Alla stazione and Al mercato (A2), Cercare casa and Ho perso il portafoglio (B1), Il vicino rumoroso (B2), Negoziare un aumento (C1). Their lines are in the voice pack.
- **CELI 3 exam track** — exam-preparation units after C1 on the course map, always open.

## Install on your phone (Obtainium)

1. Install Obtainium on the phone.
2. **Add app** → paste `https://github.com/Gleaped/ItalianLearning` → **Add**.
3. Obtainium picks the `italiano-<version>.apk` attached to the latest GitHub Release and installs it.
   Every push to `main` produces a new release (`v0.1.<run number>`), which Obtainium offers as an update.

Releases are always signed with the same key (see *Signing*), so updates install over the previous version.

## Build locally

Prerequisites: JDK 17 or 21 and the Android SDK (Android Studio installs it; set `ANDROID_HOME` or
create `local.properties` with `sdk.dir=...`). The Gradle wrapper downloads Gradle 9.5.0 itself.

```bash
./gradlew testDebugUnitTest   # unit tests (grading, SRS, reminders, content parsing)
./gradlew lintDebug           # Android lint
./gradlew assembleDebug       # app/build/outputs/apk/debug/   (id com.gleaped.italianlearning.debug)
./gradlew assembleRelease     # app/build/outputs/apk/release/ (minified; signed if the signing env vars are set)
```

Versioning: `versionCode` = `GITHUB_RUN_NUMBER` (1 locally), `versionName` = `0.1.<run number>`.

### Toolchain

| Component | Version |
|---|---|
| Android Gradle Plugin | 9.3.1 (built-in Kotlin support) |
| Gradle | 9.5.0 |
| Kotlin (+ Compose compiler & serialization plugins) | 2.4.20 |
| KSP (Room) | 2.3.12 |
| Compose BOM | 2026.09.00 |
| Room | 2.8.5 · DataStore 1.2.0 |

All versions live in [`gradle/libs.versions.toml`](gradle/libs.versions.toml).

## CI

[`.github/workflows/android.yml`](.github/workflows/android.yml) runs on every push, pull request and manual
dispatch: `./gradlew testDebugUnitTest lintDebug assembleRelease`, then uploads the APK as a workflow
artifact. On pushes to `main` it also creates the GitHub Release that Obtainium reads.

## Signing

The release signing key is **not** in the repository. CI reads it from two repository secrets:

- `ITALIANO_KEYSTORE_BASE64`: the PKCS12 keystore, base64-encoded (`base64 -w0 italiano-sideload.jks`)
- `ITALIANO_KEYSTORE_PASSWORD`: its store/key password (alias `italiano`)

Optional overrides: `ITALIANO_KEY_ALIAS`, `ITALIANO_KEY_PASSWORD` (environment variables read by `app/build.gradle.kts`).

Without the secrets, CI still runs tests and lint and builds an **unsigned** APK artifact, but publishes
no Release. Obtainium can only update the app if every release carries the same signature, so keep a
backup of the keystore: losing it means uninstalling and reinstalling the app.

To sign locally, export `ITALIANO_KEYSTORE_PATH` and `ITALIANO_KEYSTORE_PASSWORD` before `./gradlew assembleRelease`.

## Adding content

Course content is plain JSON under `app/src/main/assets/course/` (`course.json` plus one file per unit in
`units/`). The format, including every exercise type, is documented in
[`docs/lesson-format.md`](docs/lesson-format.md). No code changes are needed: mark a unit
`"available": true` in `course.json` and add `units/<unitId>.json`. The unit test
`ContentParserTest.shippedContentParses` parses all shipped content on every CI run, so a broken file fails
the build instead of the app. Unknown exercise types are shown as "needs a newer version" and can be skipped.

## Architecture

```
app/src/main/java/com/gleaped/italianlearning/
  content/      JSON models + parser (pure Kotlin, unit-tested)
  domain/       grading, SM-2, reminder planning, streak/unlock rules (pure Kotlin, unit-tested)
  data/         Room database, DataStore settings, asset loader, LearningRepository
  reminders/    AlarmManager scheduling, notification, boot/time-change receivers
  speech/       TextToSpeech wrapper, SpeechRecognizer composable
  ui/           Compose screens: home, course, lesson (+ exercise views), grammar, lookup, review, settings, navigation
```

Reminder scheduling uses a single inexact `AlarmManager.setAndAllowWhileIdle` alarm for the next reminder
rather than WorkManager: reminders are tied to wall-clock times the user chose, which WorkManager cannot
target, and inexact alarms need no exact-alarm permission. Alarms are re-armed on app start, after each
reminder, and on boot, time and time-zone changes.

## Licence

See [LICENSE](LICENSE).
