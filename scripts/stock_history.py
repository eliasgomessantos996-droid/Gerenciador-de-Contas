#!/usr/bin/env python3
"""Renews app/src/main/res/raw/stock_history.txt, the history of the normal shop that comes with the app.

It comes from the Blox Fruits Wiki (Module:Stock History), where players write down by hand what the shop had, so every
line is checked before it goes in: the time, the names, and what the Vulcan site says about when each fruit was last
there. A line that fails is left out and shown. Nothing of the Vulcan site goes into the file.

Run it from the root of the repository, with only the standard library of Python 3:

    python3 -I scripts/stock_history.py
"""

import datetime as dt
import json
import re
import sys
import urllib.parse
import urllib.request

FIRST_YEAR = 2026
OUTPUT = "app/src/main/res/raw/stock_history.txt"
CATALOG = "app/src/main/java/com/gerenciadordecontas/domain/FruitCatalog.kt"
WIKI = "https://blox-fruits.fandom.com/api.php"
SITE = "https://vulcanvalues.com/stock"
CYCLE = dt.timedelta(hours=4)

HEADER = """\
# O que a loja normal de Blox Fruits vendeu, troca por troca.
#
# Fonte: Blox Fruits Wiki, "History of Stock" (Module:Stock History/Data), escrito pelos colaboradores da wiki.
# https://blox-fruits.fandom.com/wiki/History_of_Stock
# Licença: CC BY-SA 3.0, https://creativecommons.org/licenses/by-sa/3.0/
# Mudanças: juntado em um arquivo só, sem as trocas que ninguém anotou e sem as linhas com erro.
# Para renovar: python3 -I scripts/stock_history.py
#
# Dia | Hora em UTC | Frutas
"""


def get(address):
    request = urllib.request.Request(address, headers={"User-Agent": "Mozilla/5.0 (Android)"})
    with urllib.request.urlopen(request, timeout=60) as answer:
        return answer.read().decode("utf-8")


def wiki_pages(titles):
    query = {
        "action": "query", "prop": "revisions", "rvprop": "content", "rvslots": "main",
        "format": "json", "formatversion": "2", "titles": "|".join(titles),
    }
    pages = json.loads(get(WIKI + "?" + urllib.parse.urlencode(query)))["query"]["pages"]
    return {page["title"]: page["revisions"][0]["slots"]["main"]["content"] for page in pages if "revisions" in page}


def months():
    """The text of each month, by (year, month)."""
    this_year = dt.datetime.now(dt.timezone.utc).year
    years = {f"Module:Stock History/Data/{year}": year for year in range(FIRST_YEAR, this_year + 1)}
    current = "Module:Stock History/Data/Current Month"
    found = {}
    for title, content in wiki_pages([*years, current]).items():
        if title == current:
            year, month = map(int, re.search(r"Month:\s*(\d{4})-(\d\d)", content).groups())
            found[year, month] = content
        else:
            for month, text in re.findall(r'\["(\d\d)"\]\s*=\s*\[\[(.*?)\]\]', content, re.S):
                if text.strip():
                    found.setdefault((years[title], int(month)), text)
    return found


def last_seen():
    """When the site last saw each fruit, by address. A fruit that is on sale has no time."""
    page = get(SITE)
    section = page[page.index('class="lastseen'):]
    section = section[:section.index("</section>")]
    seen = {}
    for address, card in re.findall(r'<a class="seen-card[^"]*" href="/values/([a-z0-9-]+)">(.*?)</a>', section, re.S):
        time = re.search(r'data-ago="([^"]+)"', card)
        if time:
            seen[address] = dt.datetime.fromisoformat(time[1].replace("Z", "+00:00"))
    return seen


def main():
    names = dict((name, fruit) for fruit, name in re.findall(r'Fruit\("([a-z_]+)", "([^"]+)"', open(CATALOG, encoding="utf-8").read()))
    seen = last_seen()
    sales, refused = {}, []
    for (year, month), text in sorted(months().items()):
        for line in text.splitlines():
            parts = [part.strip() for part in line.split("|")]
            if len(parts) != 3 or not parts[0].isdigit():
                continue
            if not parts[2] or parts[2].startswith("N/D"):
                continue
            fruits = [name.strip() for name in parts[2].split(",")]
            try:
                hour, minute = map(int, parts[1].split(":"))
                at = dt.datetime(year, month, int(parts[0]), hour, minute, tzinfo=dt.timezone.utc)
            except ValueError:
                refused.append((line, "no such time"))
                continue
            strange = [name for name in fruits if name not in names]
            late = [
                name for name in fruits
                if names.get(name, "").replace("_", "-") in seen and at + CYCLE > seen[names[name].replace("_", "-")] + dt.timedelta(minutes=30)
            ]
            if at.hour % 4 or at.minute:
                refused.append((line, "the shop does not change at this time"))
            elif at > dt.datetime.now(dt.timezone.utc):
                refused.append((line, "has not happened yet"))
            elif strange:
                refused.append((line, f"unknown: {strange}"))
            elif len(set(fruits)) != len(fruits):
                refused.append((line, "the same fruit twice"))
            elif late:
                refused.append((line, f"the site has not seen them since: {late}"))
            elif at in sales:
                refused.append((line, "twice"))
            else:
                sales[at] = fruits

    with open(OUTPUT, "w", encoding="utf-8", newline="\n") as file:
        file.write(HEADER)
        month = None
        for at in sorted(sales):
            if (at.year, at.month) != month:
                month = at.year, at.month
                file.write(f"\nMonth: {at:%Y-%m}\n")
            file.write(f"{at:%d | %H:%M} | {', '.join(sales[at])}\n")

    for line, why in refused:
        print(f"left out: {line} ({why})")
    first, last = min(sales), max(sales)
    changes = int((last - first) / CYCLE) + 1
    print(f"{len(sales)} of {changes} changes, from {first:%Y-%m-%d %H:%M} to {last:%Y-%m-%d %H:%M} UTC")


if __name__ == "__main__":
    sys.exit(main())
