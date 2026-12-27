#!/usr/bin/env python3
"""Writes "Vivere in Italia" (viv-a2, viv-b1, viv-b2, viv-c1) and the two units on feelings (cuo-b1, cuo-b2), the one on money and offices (sol-b2) the one on chat (chat-b1) and the one on staying in Italian (res-b1) into the course.

    python3 -B tools/authoring/vivere/build.py

The lessons are in a2.py, b1.py, b2.py, c1.py, cuore_b1.py, cuore_b2.py, soldi_b2.py, chat_b1.py and restiamo_b1.py, written with the short names of kit.py.
"""
import json
import zlib
from pathlib import Path

import a2
import b1
import b2
import c1
import chat_b1
import cuore_b1
import cuore_b2
import restiamo_b1
import soldi_b2

ASSETS = Path(__file__).resolve().parents[3] / "app" / "src" / "main" / "assets" / "course"


def placed(where, options, answer):
    """The options in another order, always the same for the same question: written by hand, the right one is too often second."""
    order = sorted(range(len(options)), key=lambda i: zlib.crc32(f"{where}{options[i]}".encode()))
    return [options[i] for i in order], order.index(answer)


def mixed(e, where):
    e = dict(e)
    if e["type"] in ("multiple_choice", "listen_choose"):
        e["options"], e["answer"] = placed(where, e["options"], e["answer"])
    if e.get("questions"):
        qs = []
        for q in e["questions"]:
            options, answer = placed(where, q["options"], q["answer"])
            qs.append({**q, "options": options, "answer": answer})
        e["questions"] = qs
    return e


def main():
    path = ASSETS / "course.json"
    course = json.loads(path.read_text(encoding="utf-8"))
    for m in (a2, b1, b2, c1, cuore_b1, cuore_b2, soldi_b2, chat_b1, restiamo_b1):
        u = dict(m.UNIT)
        uid = u["id"]
        summary = u.pop("summary")
        lessons = []
        for i, l in enumerate(m.LESSONS, 1):
            lid = f"{uid}-l{i}"
            exercises = [{"type": e["type"], "id": f"{lid}-e{n:02d}", **{k: v for k, v in mixed(e, f"{lid}{n}").items() if k != "type"}} for n, e in enumerate(l["exercises"], 1)]
            lessons.append({"id": lid, **{k: v for k, v in l.items() if k != "exercises"}, "exercises": exercises})
        data = {"id": uid, "level": u["level"], "title": u["title"], "format": 2, "module": u["module"], "objective": u["objective"],
                "grammarFocus": u["grammarFocus"], "remedialUnitIds": u["remedialUnitIds"],
                "vocabulary": [{"it": it, "en": en, "example": ex} for it, en, ex in m.VOCAB], "grammarTips": m.TIPS, "lessons": lessons}
        (ASSETS / "units" / f"{uid}.json").write_text(json.dumps(data, ensure_ascii=False, indent=2) + "\n", encoding="utf-8")
        ref = next((x for x in course["units"] if x["id"] == uid), None)
        if ref is None:
            same = [x for x in course["units"] if x["level"] == u["level"]]
            ref = {"id": uid, "level": u["level"], "order": max(x["order"] for x in same) + 1}
            course["units"].insert(course["units"].index(same[-1]) + 1, ref)
        ref.update(title=u["title"], summary=summary, available=True, module=u["module"])
    path.write_text(json.dumps(course, ensure_ascii=False, indent=2) + "\n", encoding="utf-8")


if __name__ == "__main__":
    main()
