# Translate the settings menu

The CarPlay settings menu comes in German and English. Units with any other language show English. If you want it in your language, you only need to fill one table, no programming.

## With a table

1. Get the table for your language. Open an issue and ask for it, or make it yourself with Python 3:

   ```text
   python texts.py new fr
   ```

   Use the two letters of your language, e.g. `fr`, `es`, `it`, `pl`, `cs`.
2. Open `fr.csv` in Excel, LibreOffice or any text editor and fill the column `text`. Leave the column `key` as it is.
3. Check it:

   ```text
   python texts.py check fr.csv
   ```

4. Send it in a pull request or attach it to an issue.

New languages come with the next release. They have to be compiled into the patch, a file on the sd-card is not enough.

## Good to know

- The column `max letters` is only a rough number, wide letters need more space. `check` counts the real width on the screen of the unit
- `check` also tells you if a letter was not checked on the unit yet. Send your file anyway, then we have to try it on a unit with your language
- Keep names like CarPlay, iPhone, PDC and Smart Display Zoom
- `language.name` is the name of your language in your language
- Please write which car brand, unit and language setting you have, so you can test it later

## Files

| File | What |
|---|---|
| `strings.csv` | all texts, one column per language |
| `texts.py` | makes, checks and adds a language |
| `widths.json` | width of every letter in the font of the unit, in pixels |
