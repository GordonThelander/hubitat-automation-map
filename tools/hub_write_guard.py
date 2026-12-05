"""PreToolUse guard for the hub's code-management tool (mcp__hubitat-rules__hub_manage_code).

Sessions deploy to the Dev hub unattended (approved 5 Dec 2026). The tool that writes app code is a gateway with no
argument matching in the allow list, so allowing it also allowed production writes and deletions. This keeps it to Dev:
- refused always: deleting apps, drivers or libraries, deleting or installing code bundles;
- refused for a production code id unless ~/.hai-board/prod-release-ok exists (a live session creates it only for an
  approved production release and removes it after): any write or create naming that id.
Production code ids: PROD_CODE_IDS below plus any listed, comma-separated, in ~/.hai-board/prod-code-ids.
A payload this cannot read is let through (the call then fails in the tool, not here). Exit 2 refuses and says why.
"""
import json
import os
import sys

PROD_CODE_IDS = set()  # none in this public repository: list them in ~/.hai-board/prod-code-ids
REFUSED = {'hub_delete_item', 'hub_delete_bundle', 'hub_install_bundle'}
WRITES = {'hub_update_app', 'hub_update_driver', 'hub_update_library', 'hub_create_app', 'hub_create_driver', 'hub_create_library'}
ID_KEYS = ('appId', 'id', 'driverId', 'codeAppId', 'libraryId', 'appTypeId')
BOARD = os.path.join(os.path.expanduser('~'), '.hai-board')


def prod_ids():
    ids = set(PROD_CODE_IDS)
    try:
        with open(os.path.join(BOARD, 'prod-code-ids'), encoding='utf-8') as f:
            ids |= {x.strip() for x in f.read().split(',') if x.strip()}
    except OSError:
        pass
    return ids


def main():
    try:
        data = json.load(sys.stdin)
    except Exception:
        return 0
    inp = data.get('tool_input') or {}
    tool = str(inp.get('tool') or '')
    args = inp.get('args') if isinstance(inp.get('args'), dict) else inp
    if tool in REFUSED:
        print('hub_write_guard: %s stays with Gordon (deleting code, or installing a bundle from elsewhere).' % tool, file=sys.stderr)
        return 2
    ids = {str(args.get(k)) for k in ID_KEYS if args.get(k) is not None}
    hit = ids & prod_ids()
    if tool in WRITES and hit and not os.path.exists(os.path.join(BOARD, 'prod-release-ok')):
        print('hub_write_guard: code %s is production. A production release needs Gordon\'s yes; a live session then '
              'creates ~/.hai-board/prod-release-ok for the release and removes it after.' % ', '.join(sorted(hit)), file=sys.stderr)
        return 2
    return 0


if __name__ == '__main__':
    sys.exit(main())
