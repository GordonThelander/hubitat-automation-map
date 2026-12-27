#!/usr/bin/env python3
"""Fail when an added line contains one of Gordon's real names (CLAUDE.md, "No real name or id from Gordon's home").

The names come from the environment variable HUB_PRIVATE_NAMES, one per line, set from the Actions secret of that
name; they are never stored in this public repository and never printed. Only the lines a change adds are checked,
so text already here is not re-reported.

  python3 tools/private_names_check.py <base> <head>
"""
import os
import re
import subprocess
import sys


def main():
    names = [n.strip() for n in os.environ.get('HUB_PRIVATE_NAMES', '').splitlines() if n.strip()]
    if not names:
        print('private-names: HUB_PRIVATE_NAMES is not set, so nothing was checked. Gordon sets it under '
              'Settings > Secrets and variables > Actions.')
        return 0
    base, head = sys.argv[1], sys.argv[2]
    pats = [re.compile(r'(?<![A-Za-z0-9])' + re.escape(n) + r'(?![A-Za-z0-9])', re.I) for n in names]
    diff = subprocess.run(['git', 'diff', '--unified=0', '--no-color', base, head],
                          capture_output=True, text=True, errors='replace')
    if diff.returncode != 0:
        print('private-names: could not diff %s..%s: %s' % (base, head, diff.stderr.strip()[:200]))
        return 1
    found = 0
    path, line = None, 0
    for raw in diff.stdout.splitlines():
        if raw.startswith('+++ '):
            path = raw[6:] if raw.startswith('+++ b/') else None
            continue
        m = re.match(r'^@@ -\S+ \+(\d+)(?:,\d+)? @@', raw)
        if m:
            line = int(m.group(1))
            continue
        if raw.startswith('+') and path:
            text = raw[1:]
            if any(p.search(text) for p in pats):
                print('private-names: %s:%d contains a real name from the home; replace it with an invented example' % (path, line))
                found += 1
            line += 1
    if found:
        print('private-names: %d line(s) to fix. The names are not printed.' % found)
        return 1
    print('private-names: no real names in the added lines.')
    return 0


if __name__ == '__main__':
    sys.exit(main())
