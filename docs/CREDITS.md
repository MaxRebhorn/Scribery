# Sources, licences and attribution

As of 8 December 2026. This is a reading of the licence texts in the source files themselves, not legal advice.

## Greek text, grammar, Strong's numbers, English glosses

**STEPBible-Data, file TAGNT** (Translators Amalgamated Greek NT), created by STEPBible.org based on work at Tyndale House, Cambridge.

- Licence: **CC BY 4.0**, as stated in the header of the file and in the README of the repository `STEPBible/STEPBible-Data`.
- Allowed: using parts of the data in software or publications without asking, reformatting and changing it (changes have to be noted, see below).
- Required: attribution to **Tyndale House and STEPBible.org** and a link to **https://STEPBible.github.io/STEPBible-Data** as the source.
- The authors ask not to republish the file as a whole, so that there stays one current source. **The TAGNT file is therefore not in this repository**, only the extract for John (`tools/data/john-*.tsv`).
- According to the file header the English glosses are "Based on Berean Study Bible, with permission, as at 1-July-2019 and adapted for this work". The Berean Standard Bible has been explicitly in the public domain since 30 April 2023 (https://berean.bible/terms.htm).

### Attribution

> Greek text, morphology and English glosses: STEPBible Data (TAGNT), created by STEPBible.org based on work at Tyndale House, Cambridge, licensed CC BY 4.0. https://STEPBible.github.io/STEPBible-Data. Glosses adapted from the Berean Study Bible (public domain).

## Changes to the source data (required by CC BY)

- Extract of John only (`tools/extract_tagnt.py`), base text **NA28** (see below); transliteration and variant columns left out.
- Unicode normalised (NFC): the Greek raised dot and question mark become `·` and `;`. Leading and trailing spaces, paragraph marks `¶` and brackets `[ ]` removed.
- Glosses cleaned up (`tools/build_manuscripts.py`): punctuation (`? ! : — ;`), verse numbers of other numbering systems (such as `{8.1}`) and full stops removed; words in brackets split into allowed variants.
- Wrong answers, difficulty levels and find biomes were **made by this project** and are not part of the source.
- All glosses are marked `draft` and have **not been checked by hand** yet.

## Other sources

- **Complete Greek Lexicon** (`complete_greek_lexicon.md`, made by `tools/gen_lexicon.py`): lemmas, transliteration, part of speech and short meanings come from **STEPBible-Data, file TBESG** (Translators Brief lexicon of Extended Strongs for Greek, STEPBible.org, Tyndale House, **CC BY 4.0**, https://STEPBible.github.io/STEPBible-Data). The word frequencies are counted by the script from the John data.
- **Philogelos** (the jokes on the ostraka): Greek text by Hierokles and Philagrios from the Eulogikon Open Corpus (https://eulogikon.org/works/anthology-anon-philogelos-jokes-tpg-aa), Public Domain Mark 1.0, numbered after Thierfelder (1968). Stored as `tools/data/src/philogelos-greek.json`, retrieved 19 November 2026. The English versions (`tools/build_ostraka.py`) are this project's own translations.
- The Spanish glosses in the TAGNT file (Marvel Bible Project) are not used.

## Notes on the licences

- **Older licence statements by STEPBible.** Older pages (the Confluence wiki, mirror repositories) mention CC BY-NC or CC BY-NC-ND. The current repository and the file header say CC BY 4.0, and those apply. For commercial use it is worth confirming this with STEPBible (the address is in their README).
- **Underlying Greek editions.** According to its description TAGNT contains "all the words from NA27/28, TR, SBL, TH, Byz, WH, Treg". The rights to the NA28 edition itself lie with the Deutsche Bibelgesellschaft. Tyndale House still offers the data under CC BY 4.0, and the mod uses words and forms, not the typeset edition.

## Base text of John

- **John 1:19 to 21:25: NA28.** Words found only in the Textus Receptus or the Byzantine text are missing (for example John 5:3b–4: verse 5:4 is not in NA28 and therefore missing; 860 of 861 verses).
- **John 7:53–8:11** (the woman caught in adultery) is included, in double brackets as in NA28. The data is built so that these verses could be hidden later.
- **John 1:1–18** (the first 21 manuscripts, made earlier) differs in one place: 1:18 has the article "ὁ" before μονογενής, as in the Tyndale House GNT and the Textus Receptus, not in NA28.
- NA28 and the Tyndale House GNT differ in about 100 verses of John 1:19–21:25, mostly in small things like articles, word order and spelling.

## Known issues in the data

- **μεθερμηνευόμενον** (John 1:38 and 1:41; manuscripts P54 and P60) has 17 letters, but the forme has 16 places.
- The wrong answers on the word tiles are generated automatically. For function words (relative pronouns, conjunctions) they are often weak or do not fit.
- Some manuscripts are very short (2–3 words, at chapter breaks and sentence ends) or long (up to 37 words, without punctuation).
