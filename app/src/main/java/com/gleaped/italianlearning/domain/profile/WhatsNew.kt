package com.gleaped.italianlearning.domain.profile

/** A one-time note after an update. Obtainium installs updates silently, so changes would otherwise go unnoticed. */
data class WhatsNewNote(val id: Int, val text: String) {
    /** The note in a list, where every line is new: "New: four more people" becomes "Four more people". */
    val plain: String get() = text.removePrefix("New: ").replaceFirstChar { it.uppercase() }

    /** Its first sentences, as many as can be taken in at a glance. The rest is a tap away. */
    val short: String get() {
        val sentences = text.split(Regex("(?<=[.!?])\\s+(?=\\p{Lu})"))
        var n = 1
        while (n < sentences.size && sentences.take(n + 1).sumOf { it.length + 1 } <= GLANCE) n++
        return sentences.take(n).joinToString(" ")
    }

    private companion object {
        const val GLANCE = 150
    }
}

object WhatsNew {
    /** Oldest first. Add a note with the next id when a release changes something a learner would notice. */
    val notes: List<WhatsNewNote> = listOf(
        WhatsNewNote(1, "New: after a few days away, Ripasso shows a lighter day instead of a pile of cards. Settings now folds the rarely used options away."),
        WhatsNewNote(2, "New: the Lettura and Ascolto libraries now reach B1 and B2, with over 100 reading texts and 120 recordings in all. Find them in the course map."),
        WhatsNewNote(3, "New: Today suggests a reading and a listening text at about the right level, wrong typed answers get a hint and a second try, and Parla is a daily round of speaking. Sound training uses several voices, Settings can raise how much you want to remember, and a C-test checks your level."),
        WhatsNewNote(4, "New: a second recorded voice style, Velluto, warm, low and unhurried. Choose it in Settings under More audio options, after the voice pack is downloaded again."),
        WhatsNewNote(5, "New: La sessione di oggi. One tap on Today and the app takes you through review, your next lesson, the items you missed and a little speaking, in that order. Skip a step or stop whenever you like."),
        WhatsNewNote(6, "New: completely new recorded voices, made with a modern Italian speech model. Choose the woman's voice and the man's voice separately, listen to each and download the ones you like in Settings, Audio & speaking."),
        WhatsNewNote(7, "New: simpler navigation. The tabs are now Oggi, Corso, Pratica, Ripasso and Progressi. Pratica holds speaking, your weak spots and every drill; Settings is the gear at the top, and Grammatica opens from the top of Corso."),
        WhatsNewNote(8, "New: Settings is a short menu of seven pages, each saying how it is set now: your name and exam, reminders, voices and audio, speaking, study, look, and backups."),
        WhatsNewNote(9, "New: the app now explains your own mistake. It marks the word that went wrong, says what you wrote, what was needed and why, and accepts more ways to say the same thing. Every mistake is kept with its reason in Progressi, Errori."),
        WhatsNewNote(10, "New: turning the phone or an incoming call no longer loses what you were writing or saying. Conversations, the diary and listening now count as practice too. When reviews pile up, new cards slow down by themselves, and the exam estimate waits for a real simulation instead of guessing from lessons."),
        WhatsNewNote(11, "New: the course can now start at A1, A2, B1 or B2, so it suits someone beginning from zero too. Choose the starting level in Settings, Studio. The dictionary also understands English: type house and it finds casa. Every voice can be heard before downloading it."),
        WhatsNewNote(12, "New: the partner in Conversazione listens better. Bad news is no longer praised, your own questions get an answer, and longer opinions are accepted in your words. Say come si dice, un momento or non lo so whenever you need to. Hands-free, in the scene, opens the microphone for you."),
        WhatsNewNote(13, "New: Oggi now has one plan. Choose Breve, Normale or Completa, about 5, 15 or 25 minutes, and it ends with a clear goodbye and what you said well. When it says Per oggi è fatta, you really are done."),
        WhatsNewNote(14, "New: calmer screens. After an answer you see one reason, and Perché? or Altro opens the rest. Pratica is now a few doors, each with one round to start with. Progressi begins with what you can do, and in A1 and A2 every instruction has its English beneath."),
        WhatsNewNote(15, "New: a simulated paper is marked like the real CELI, part by part, and that is what the estimate now uses. After a reading you can tell it back in your own words and compare. Grammar cards in Ripasso ask a different sentence each time."),
        WhatsNewNote(16, "New: a backup now holds your settings too, and the app keeps a weekly safety copy of its own (Settings, Dati e backup). Voice downloads carry on after a lost connection, and Voci e audio says when newer recordings are ready."),
        WhatsNewNote(17, "New: after a spoken answer in a lesson, you may get one more question about what you said. It is never marked. Lessons also practise ninety unit words that no exercise used before, and Cosa so fare shows what still holds weeks later."),
        WhatsNewNote(18, "New: a third CELI 3 simulation, with exactly the exam's tasks and numbers: two texts to complete, seven sentences to rebuild and ten sentences to complete by ear."),
        WhatsNewNote(19, "New: in the lesson recordings where two people talk, each now has their own voice, and someone who says sono andata sounds like a woman. Download the newer recordings in Settings, Voci e audio, to hear it."),
        WhatsNewNote(20, "New: hold a finger on an Italian word on any screen, in a conversation too, and see what it means. All its forms open at the one you met. A verb's page has a round on that verb alone and shows your own slips with it. After a listening question you see the words that held the answer."),
        WhatsNewNote(21, "New: the people in Conversazione remember you. Go back to a scene you have finished and Marco, Giulia or the waiter greets you as someone they know."),
        WhatsNewNote(22, "New: La tua voce nel tempo, in Progressi. Answer one question aloud today and again in a few weeks, then hear the two side by side. The recordings stay on this phone."),
        WhatsNewNote(23, "New: Radio and In cammino keep playing with the screen off, and you can pause them from the lock screen or your earbuds. In cammino now answers in the natural recorded voices. After a long break, reminders come less and less often, and on a day you have practised they stay quiet."),
        WhatsNewNote(24, "New: read what you said. After the oral exam, a speaking task or retelling a text, the app can write your answer down and show the linking words and structures you used. It needs one of the on-device recognisers from Settings, Parlare, and nothing leaves the phone."),
        WhatsNewNote(25, "New: every fourth session brings back questions from older lessons, with the rules mixed up and the ones you have not seen for weeks first."),
        WhatsNewNote(26, "New: tap a line in Cosa so fare to hear what it sounds like, and at the end of a session hear how tomorrow's lesson starts. Twenty-four more lessons now end with something to say aloud."),
        WhatsNewNote(27, "New: the photo tasks of the oral exam now have a picture to describe, drawn for the app, in the exams and in the lessons. Oggi also shows the week as a row of painted tiles, one for each day you practised."),
        WhatsNewNote(28, "New: six more people to talk to in Conversazione: a chat about family, an invitation by phone, telling a holiday, a friend moving house, impossible questions on a train and a residents' meeting. Two of them are made for the congiuntivo. After a writing task or a listening lesson you can now tell it aloud and hear yourself."),
        WhatsNewNote(29, "New: updating a recorded voice now fetches only the new lines instead of the whole voice. A month after you record your voice, Oggi offers to do it again so you can hear the difference."),
        WhatsNewNote(30, "New: the people in Conversazione understand far more of what you say. They notice bad news, hear what you turned down, answer more of your questions, and take any name or town."),
        WhatsNewNote(31, "New: four more conversations for beginners (an ice cream, a taxi, a classmate, a hotel). And one session in four is now built around a text to read or listen to."),
        WhatsNewNote(32, "New: fill-in questions say which form they want, and questions with two possible answers now accept both. The voices read only the Italian: no names, slashes or English tasks."),
        WhatsNewNote(33, "New: tap words into a text instead of typing them, and other good word orders count as right. The first day is a full session, and the longest answer is no longer a giveaway."),
        WhatsNewNote(34, "New: 2,800 of the most common words of Italian now have a short, clear meaning and an everyday sentence, written for this app. You see them on the daily word cards in Ripasso, also on the cards you already have, and first of all in the dictionary."),
        WhatsNewNote(35, "New: translations accept far more ways to say the same thing. Vengo da Londra is as right as sono di Londra, and when you use your own words the app shows you the other way to say it."),
        WhatsNewNote(36, "New: spoken answers are judged more fairly. Penso che or secondo me, either is enough, and a whole sentence in your own words is never simply wrong."),
        WhatsNewNote(37, "Corrected: almost 3,000 dictionary entries. Ho seguito, sono esistito, la canzone, gli occhiali. Coniuga now takes ho finito and sono finito alike."),
        WhatsNewNote(38, "New: the check on your writing now sees grammar too: la problema, ho andato, voglio vado, ho bisogno comprare. It says what belongs there and why. Looking up trasferirmi, accorgo or casetta now finds the word."),
        WhatsNewNote(39, "New: at the end of a conversation, and when a spoken answer is written down, the app also points out up to three grammar slips it heard, with the reason. The check on your writing knows about fifty more."),
        WhatsNewNote(40, "New: the Quaderno degli errori, in Progressi, now also keeps the slips from your own writing and conversations, and counts them towards the rules worth reading again."),
        WhatsNewNote(41, "New: Grammatica starts from zero, with twelve new pages: pronunciation, numbers and dates, questions, piacere, verbs with a and di, and more. Every rule in a lesson opens the right page, and questions and answers are read by two voices."),
        WhatsNewNote(42, "Conversazioni: the people you talk to follow you better. They answer more of your questions, understand when you turn something down or change your mind, and take a whole order in one sentence."),
        WhatsNewNote(43, "New: La chiave di ottone, a story in sixteen episodes that starts with the simplest Italian and grows with you. Find it under Corso, Biblioteca di lettura. Leggi e ascolta now keeps one voice for the whole text."),
        WhatsNewNote(44, "New: two more people to talk to in Conversazione. Make up with a friend whose exhibition you missed (se avessi potuto, sarei venuto), or win a town councillor over to your idea for the neighbourhood (purché, affinché, a meno che non)."),
        WhatsNewNote(45, "New: two more full papers for the CELI 3 oral, with new pictures, texts and role-plays. There are five now, under Pratica, Esame."),
        WhatsNewNote(46, "New: La chiave di ottone goes on. Four more episodes at B2, told in the passato remoto like a real novel: a page is missing from the recipe book, and everyone is a suspect."),
        WhatsNewNote(47, "New: four more people to talk to in Conversazione: a chatty hairdresser, a helpline when the internet is down, a friend planning a surprise party, and Beatrice, who wants to argue about a film."),
        WhatsNewNote(48, "New: every lesson from A1 to C1 now has something to say aloud. 42 lessons had only reading and writing until now. In Conversazione, people hear certo, un'altra volta and al primo piano for what they are."),
        WhatsNewNote(49, "New: La chiave di ottone now comes to you, one episode at a time, in the session of the day. Breve has people to talk to as well, no word is asked twice, and Oggi says how many minutes today's plan really takes. A session you leave halfway is still there when you come back."),
        WhatsNewNote(50, "New: the people in Conversazione understand ci sta, boh, fai tu and non ce la faccio, take a no for a no, and a scene only counts as finished when your answers fit. And Matteo sends you one of his endless voice messages."),
        WhatsNewNote(51, "New for the exam: 24 writing tasks with model answers, compositions and letters in turn. A text gets a mark only when you have scored all four criteria, and a timed paper is now as on the day, without dictionary or slow playback."),
        WhatsNewNote(52, "New: simulations 1 and 2 now have exactly the tasks and numbers of the real CELI 3 paper, like the third. Numeri al volo and In cammino use the recorded voices: download the newer recordings in Settings, Voci e audio, to hear them."),
        WhatsNewNote(53, "New: three more people to talk to in Conversazione. Nonna Ada, who thinks nobody eats enough, a vet who looks after Leo, and a bookseller with an opinion on everything."),
        WhatsNewNote(54, "New: eight more lessons where the course had a gap: questo and quello, quel and bel, qualche and alcuni, le uova, verbs with a and di, far riparare, il cui, che tempaccio. Registra e confronta now draws your voice under the model's, so you can see the rhythm."),
        WhatsNewNote(55, "New: for the exam, the simulations now give two sentences to join your own way, texts show a mark for every gap, and in the oral role-play the examiner answers back. Half-done papers and lessons are all kept."),
        WhatsNewNote(56, "New: the lessons' voices turn your music down while they speak, stop when a call comes in or the earbuds come out, and Conversazione understands a plain sì, alle 7 and I can't on Friday."),
        WhatsNewNote(57, "New: a session for the walk or the bus. Under the plan on Oggi, In giro? is fifteen hands-free minutes to hear and say, and it counts as your day. Radio now lasts ten minutes, goes on by itself and plays the story too, and your earbuds can skip or repeat."),
        WhatsNewNote(58, "New: more to do after B2. A unit about what Italians mean but don't say (irony, a kind refusal, words for hard moments), four recordings of people talking as they really do, a friend with a very big favour to ask, gossip at the coffee machine, and a drill on word families. When the course is done, the daily plan goes on with your own writing and speaking."),
        WhatsNewNote(59, "New: your diary and essays are safer. Every text is kept, a draft goes away only once the text is really stored, and a backup can be restored without staying on the screen."),
        WhatsNewNote(60, "New: after a break the cards come back over three easy days, the words you most likely still know first. Oggi counts every day of Italian you have ever done. And at the end of a session the app may ask what your Italian is for."),
        WhatsNewNote(61, "New: ten short lessons for everyday Italy and for your ear: days and dates, asking for help, your morning, first words about yesterday, colours, station announcements, telling a story in order, which part of a word is strong, and how words run together. In the first levels, questions now have their English underneath."),
        WhatsNewNote(62, "New: six more people to talk to, among them a plumber with no time and a nurse in the emergency room, and scenes you know can go differently the second time. The microphone waits while you think, and what went wrong in a conversation comes back another day in Parla. On a walk, In cammino can now ask you questions."),
        WhatsNewNote(63, "New: every other day the plan starts with talking and leaves the cards for last, and there are fewer of them. The last days before an exam are calm. Two first conversations for beginners, and a C1 unit on weighing the news, figures and holding the floor."),
        WhatsNewNote(64, "New: the voices now say sàbato, not sabàto. Every recording was measured, and the 2,500 with a word stressed in the wrong place were made again: update the voices in Settings, Voci e audio. Also new: what to answer to auguri, being a guest at somebody's table, going from Lei to tu, paying for a friend, chats, wrong numbers and the public office, and at C1, words that praise or blame."),
        WhatsNewNote(65, "New: Italian as people really speak it. Boh, uffa and magari; accidenti and meno male; what the hands say; and Italiani d'Italia, with recordings from Naples, Florence, Sicily and Sardinia. Also small talk in the lift, thinking aloud, telling a story and proposing a toast. Four more people to talk to: Dario during the match, signora Concetta on the train, Irene in a lift that has stopped, and a policeman who needs a witness."),
        WhatsNewNote(66, "New: Reagisci al volo, in Pratica, Parlare. Somebody tells you something, a stolen bike, a new job, an apology, and you react at once: che rabbia, in bocca al lupo, figurati. What you miss comes back another day. Also two lessons for when talking gets hard: Come, scusi? when somebody speaks too fast, and Ce l'hai con me? for hurt feelings and making peace."),
        WhatsNewNote(67, "New: the daily word cards go on. 2,500 more words, up to the 6,000 most common of Italian, now have a short, clear meaning and an everyday sentence written for this app, and the dictionary shows them first. Cards you already have are updated by themselves."),
        WhatsNewNote(68, "New: Guarda e racconta. Six new pictures to describe (the beach, a trattoria, moving day, a bus stop in the rain, a shared garden, an office at half past seven), with six lessons from A2 to B2, and two more full papers for the CELI 3 oral. There are seven now."),
        WhatsNewNote(69, "New: more than twice as many Collocazioni (fare la valigia, avere torto, dare le dimissioni) and twice as many Famiglie di parole, which now start at A2: pizza, pizzeria, pizzaiolo. Trappole has 70 more traps for B1 and B2 (permettersi, farcela, se l’avessi saputo). All are under Pratica."),
        WhatsNewNote(70, "New for the first weeks: buy bread from Gino the baker, go to Giulia's birthday party, and learn what to say when you ring somebody up: Pronto? C'è Luca? And at B2, how to talk a friend into something: dai, fidati!"),
        WhatsNewNote(71, "New: Oggi says in a few words what every step of the plan is and how long it takes, and Normale stays at about 20 minutes at most. La tua voce, a short oral exam (Prova orale) and Reagisci al volo now take turns in the plan."),
        WhatsNewNote(72, "New at C1: write for real readers. Answer an editorial, review a book, turn a noisy meeting into calm minutes, give a short speech, and cut a text by a third. Three lessons on sounding Italian, five on fine points of grammar, eight longer texts, four long recordings and eighty advanced phrases for the drills. And ten writing tasks, one a week, under Corso, Laboratorio di scrittura."),
        WhatsNewNote(82, "New: the app opens faster, and Oggi shows its plan at once, complete. The dictionary finds the everyday word first when you type English: receipt gives scontrino, to miss gives mancare."),
        WhatsNewNote(83, "New: the check of your own texts sees much more: a lost accent (perche, non e vero, c'e), a missing article (ho perso mio libro), quello libro, una rossa macchina, sono visto un film. It was tried on half a million correct sentences, so that it leaves good Italian alone."),
        WhatsNewNote(84, "New: the people in Conversazione understand far more answers. All 58 scenes were tried with 700 replies nobody had planned: un chilo di pomodori, perché no, preferisco un tè. And your questions get a real answer more often."),
        WhatsNewNote(85, "New: more right answers count. The drills on verbs, connectors, prepositions, numbers and Lei take the other right forms too (ricevei and ricevetti). After the check you can correct your own text before you finish, and in a role-play your turn opens at once."),
        WhatsNewNote(111, "New: Fai tu le domande, in Pratica, Parlare. In the scenes people ask and you answer; here you lead. Fourteen people to get to know, six things to find out about each, and only your own questions to do it with."),
        WhatsNewNote(112, "New: Dillo con altre parole, also in Parlare. You see a word in English and describe it in Italian until Chiara or Marco guesses it, which is what keeps a real conversation going when a word is missing. Both take turns in the plan of the day."),
        WhatsNewNote(113, "New: La tua mossa, in Parlare too: the small phrases that steer a conversation. Agree, disagree politely, buy time, break in, change the subject, take your leave, each at the moment it is needed."),
        WhatsNewNote(114, "New: A raffica, eight sentences and one change, with no tapping: Oggi mangio a casa, ieri ho mangiato a casa. For the forms you know but do not yet have ready when you speak, from the passato prossimo to se l'avessi saputo."),
        WhatsNewNote(115, "New: three short lessons on keeping a conversation alive: a question from their own words (A2), getting round a missing word (B1), and Scusa se ti interrompo (B2). Find them in the course among the speaking units."),
        WhatsNewNote(116, "New, if you want it: Quattro chiacchiere, in Pratica, Parlare. Talk about anything with Giulia or Marco, played by a language model that runs on your phone. It is a download of about 2.5 or 3.5 GB, asked for once; after that it needs no connection and nothing you say leaves the phone. It keeps a talk going well, but it can be wrong about facts, so the corrections come from the app."),
        WhatsNewNote(117, "New: Fai da interprete, in Pratica, Parlare. Your friend Sam speaks only English, the waiter, the doctor or the builder only Italian, and you speak for both. You hear Italian and tell Sam what it means; Sam says something and you put it into Italian your own way."),
        WhatsNewNote(118, "New: Non sono d'accordo, in Pratica, Parlare. Sixteen people with an opinion, from the sea in summer to whether languages are still worth learning, and you hold the other side: a reason, an example, sì però, and a proposal of your own. The list under Parlare is now in three parts, so it is easier to choose."),
    )

    /** The newest note the learner has not dismissed yet. */
    fun pending(seen: Int, all: List<WhatsNewNote> = notes): WhatsNewNote? =
        unseen(seen, all).firstOrNull()

    /** Everything new since the last note the learner dismissed, newest first. One update can bring many. */
    fun unseen(seen: Int, all: List<WhatsNewNote> = notes): List<WhatsNewNote> =
        all.filter { it.id > seen }.sortedByDescending { it.id }
}
