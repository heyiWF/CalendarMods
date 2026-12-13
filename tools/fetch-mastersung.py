"""Import Master Sung's simplified Chinese daily almanac. Not run by Gradle."""
import argparse
import gzip
import re
import time
from datetime import date, timedelta
from pathlib import Path
from urllib.request import urlopen

ROOT = Path(__file__).resolve().parents[1]
CACHE = ROOT / "build/mastersung"
OUTPUT = ROOT / "app/src/main/resources/mastersung"
URL = "http://www.mastersung.com/almanac/index?date="
# Confirmed gaps within otherwise published months. Never silently drop another day.
GAPS = {date(2015, 4, 15), date(2015, 4, 25)}


def extract(day, html):
    # An out-of-range request also returns HTTP 200. Only accept the requested day.
    if day in GAPS and "没有记录</h3>" in html:
        return None
    western = f"{day.year}年{day.month}月{day.day}日"
    if "每日通胜" not in html or f'<li class="date_west">{western}</li>' not in html:
        raise ValueError(f"{day}: missing record, unexpected language or wrong date")

    def block(name):
        matches = re.findall(rf'<div class="taboo {name}">(.*?)</div>', html, re.S)
        if len(matches) != 1:
            raise ValueError(f"{day}: expected one {name} block")
        return matches[0].strip()

    def items(name):
        content = block(name)
        if not re.fullmatch(r"<ul>\s*(?:<li>[\u4e00-\u9fff]+</li>\s*)*</ul>", content):
            raise ValueError(f"{day}: unexpected {name} list {content!r}")
        return " ".join(re.findall(r"<li>(.*?)</li>", content))

    verdict = block("badDay")
    if not re.fullmatch(r"[\u4e00-\u9fff]*", verdict):
        raise ValueError(f"{day}: unexpected verdict {verdict!r}")
    # Empty columns are meaningful, including a completely blank Lunar New Year.
    return "|".join((f"{day:%m%d}", items("dos"), items("donts"), verdict))


def row(day):
    cached = CACHE / f"{day}.html.gz"
    if cached.exists():
        return extract(day, gzip.decompress(cached.read_bytes()).decode("utf-8"))
    time.sleep(0.2)
    with urlopen(URL + day.isoformat(), timeout=30) as response:
        page = response.read()
    result = extract(day, page.decode("utf-8"))
    if result is not None:
        cached.write_bytes(gzip.compress(page, mtime=0))
    return result


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("first_year", type=int)
    parser.add_argument("through", type=date.fromisoformat, help="last published day, YYYY-MM-DD")
    args = parser.parse_args()
    if not 1 <= args.first_year <= args.through.year:
        parser.error("first_year must be positive and no later than through")
    CACHE.mkdir(parents=True, exist_ok=True)
    OUTPUT.mkdir(parents=True, exist_ok=True)
    for year in range(args.first_year, args.through.year + 1):
        first = date(year, 1, 1)
        last = min(date(year, 12, 31), args.through)
        count = (last - first).days + 1
        days = (first + timedelta(days=i) for i in range(count))
        rows = [record for day in days if (record := row(day)) is not None]
        destination = OUTPUT / f"{year}.txt"
        if destination.exists() and len(destination.read_text(encoding="utf-8").splitlines()) > len(rows):
            parser.error(f"refusing to truncate {destination}")
        destination.write_bytes(("\n".join(rows) + "\n").encode("utf-8"))
        print(year, len(rows))


if __name__ == "__main__":
    main()
