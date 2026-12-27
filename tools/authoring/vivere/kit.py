"""Short names for writing lessons by hand: each function returns one exercise of the course format."""


def warm(sentence, answers, why, how="Riscaldamento: completa."):
    return {"type": "gap_fill", "stage": "warmup", "instruction": how, "sentence": sentence, "answers": answers, "explanation": why}


def note(title, body, examples):
    return {"type": "grammar_note", "stage": "learn", "topic": "", "title": title, "body": body,
            "examples": [{"it": it, "en": en} for it, en in examples]}


def gap(sentence, answers, why, how="Completa."):
    return {"type": "gap_fill", "stage": "practise", "instruction": how, "sentence": sentence, "answers": answers, "explanation": why}


def pick(prompt, options, answer, why, how="Scegli la risposta giusta."):
    return {"type": "multiple_choice", "stage": "practise", "instruction": how, "prompt": prompt, "options": options, "answer": answer, "explanation": why}


def hear(audio, question, options, answer, why, how="Ascolta e rispondi."):
    return {"type": "listen_choose", "stage": "practise", "instruction": how, "audioText": audio, "question": question,
            "options": options, "answer": answer, "explanation": why}


def write_down(audio, why):
    return {"type": "listen_transcribe", "stage": "practise", "instruction": "Ascolta e scrivi.", "audioText": audio, "answers": [audio], "explanation": why}


def pairs(items, why, how="Abbina."):
    return {"type": "match_pairs", "stage": "practise", "instruction": how, "pairs": [{"left": l, "right": r} for l, r in items], "explanation": why}


def sort(buckets, items, why, how):
    return {"type": "sort_buckets", "stage": "practise", "instruction": how, "buckets": buckets,
            "items": [{"text": t, "bucket": b} for t, b in items], "explanation": why}


def change(source, cue, answers, why, how):
    return {"type": "transform", "stage": "practise", "instruction": how, "source": source, "cue": cue, "answers": answers, "explanation": why}


def translate(source, answers, why, also=()):
    e = {"type": "translate", "stage": "practise", "instruction": "Traduci.", "direction": "en_it", "source": source, "answers": answers, "explanation": why}
    if also:
        e["also"] = list(also)
    return e


def fix(sentence, answers, why):
    return {"type": "error_correction", "stage": "practise", "instruction": "C'è un errore. Riscrivi la frase giusta.", "sentence": sentence,
            "answers": answers, "explanation": why}


def read(title, passage, questions):
    return {"type": "reading", "stage": "practise", "instruction": "Leggi e rispondi.", "title": title, "passage": passage,
            "questions": [{"question": q, "options": o, "answer": a} for q, o, a in questions]}


def cloze(text, gaps, why, how="Completa il testo: una parola per spazio."):
    return {"type": "cloze_text", "stage": "practise", "instruction": how, "text": text, "gaps": [{"answers": g} for g in gaps], "explanation": why}


def shadow(text, english):
    return {"type": "shadow", "stage": "use", "instruction": "Ascolta e ripeti subito dopo, con la stessa melodia.", "text": text, "translation": english}


def play(scenario, voice, turns, why):
    """[turns]: a string is the partner's line, a tuple (model, hint, keywords) the learner's."""
    out = [{"speaker": "npc", "text": t} if isinstance(t, str) else {"speaker": "you", "text": t[0], "hint": t[1], "keywords": t[2]} for t in turns]
    return {"type": "roleplay", "stage": "use", "partnerVoice": voice, "instruction": "Rispondi ad alta voce.", "scenario": scenario, "turns": out, "explanation": why}


def say(prompt, keywords, model):
    return {"type": "speak_respond", "stage": "use", "instruction": "Rispondi a voce.", "prompt": prompt, "keywords": keywords, "modelAnswer": model}


def compose(prompt, low, checklist, model):
    return {"type": "free_write", "stage": "use", "instruction": "Scrivi.", "prompt": prompt, "minWords": low, "checklist": checklist, "modelAnswer": model}


def lesson(title, goal, takeaway, *exercises, minutes=10):
    return {"title": title, "minutes": minutes, "goal": goal, "takeaway": takeaway, "exercises": list(exercises)}
