"""Which example sentences a learner of any age may meet while looking up a word.

The dictionary explains coarse words like any other, but its example sentences come from open
collections (Tatoeba, Wiktionary), where a sentence about sex, suicide or assault can turn up under a
word as plain as "combinare" or "tentare". Those sentences are left out; the words stay.
"""
import os
import re

_EN = re.compile(
    r"\b(fuck\w*|(bull|horse)?shit\w*|cunts?|cocks?|dicks?|dildos?|pussy|whores?|slut\w*|bitch\w*|sex|sexy|sexual\w*|porn\w*"
    r"|masturbat\w*|naked(?! eye)|nude|orgasms?|penis\w*|vagina\w*|rape[sd]?|raping|rapists?|nigg\w*|fag(got)?s?"
    r"|bastards?|assholes?|ass|suicid\w*|kill(ed|s|ing)? (?:my|your|him|her|them)sel(f|ves)|blow ?jobs?|boobs?|tits|horny"
    r"|hard on|erections?|condoms?|prostitut\w*|brothels?|pedoph\w*|incest\w*|aroused|(make|made|making) love|making out"
    r"|(his|her|my|your) breasts?|hooker|piss\w*|hanged (?:him|her|my)self|hanging (?:him|her|my)self|semen|syphilis|cocaine?|heroin addict)\b", re.I)
_IT = re.compile(
    r"\b(cazz\w+|figa|troi[ae]|troiett\w+|puttan\w+|stronz\w+|merd\w+|fottut\w+|fotter\w+|vaffanculo|fanculo|culo|coglion\w+"
    r"|pompin\w+|scopar\w+|scopat\w+|stupr\w+|suicid\w+|orgasm\w+|pene|sesso|sessual\w+|bastard\w+|froci\w*|negr[oi]|porn\w+"
    r"|masturb\w+|prostitut\w+|uccidersi|si è uccis[oa]|impicc(ò|arsi|ato|ata|andosi)|togliersi la vita|mignott\w+|tette|cocaina)\b", re.I)


def fit_for_everyone(italian: str, english: str = "") -> bool:
    return not (_IT.search(italian or "") or _EN.search(english or ""))


with open(os.path.join(os.path.dirname(os.path.abspath(__file__)), "data", "wrong_examples.tsv"), encoding="utf-8") as _fh:
    _WRONG = {line.rstrip("\n") for line in _fh if not line.startswith("#")}


def good_example(italian: str, english: str = "") -> bool:
    """Fit for everyone, and not one of the sentences whose Italian is wrong (data/wrong_examples.tsv)."""
    return fit_for_everyone(italian, english) and " ".join((italian or "").split()) not in _WRONG
