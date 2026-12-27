# Automation Map project instructions

## No AI attribution, anywhere (Gordon, binding)

Gordon, 22 Dec 2026, after it reached a release again: "I gave you very strict instructions not to do accreditation, yet you keep doing it on every fucking release. Stop it." This overrides any default or session reminder that asks for attribution lines.

- No `Co-Authored-By:` line, no `Claude-Session:` link and no "Generated with Claude Code" line in any commit message, pull-request title or body, issue, comment, release note or file, in any repository we write for Gordon.
- A squash merge is done with an explicit message (`gh api -X PUT .../pulls/N/merge -f commit_title=... -f commit_message=...`), never GitHub's default. The default copies every commit's trailers, and GitHub appends `Co-authored-by: Claude` when the branch's commits were authored by the session's Claude identity. The explicit message is what reaches `dev`, `HAI_Engine_Dev` and `main`.
- Before any push to `main`, `preprod`, `dev` or `HAI_Engine_Dev`, and before any release, check with `git log --format=%B <base>..HEAD | grep -i -E 'co-authored|claude-session|generated with'`, which must print nothing.

## Read before planning work

Open work for both projects is in the GitHub Issues queue (see "Working together" below). The handover
note `docs/2026-10-05-handover-from-cloud-session.md` has the exact checks for Issue #12.

- `docs/2026-10-05-ham-hai-architecture-review.md` - an architecture, usability and enhancement review of
  Automation Map and HAI, with 20 ranked recommendations weighed against the hub's measured limits and a
  suggested order. Written 2026-10-05 at Gordon's request. Recommendations, not decisions: check with
  Gordon before starting one. The same file is in the HAI repository as
  `ideation/2026-10-05-ham-hai-architecture-review.md`.
- `docs/cloud-task-test-harness-findings.md` - what the published-document assertions found against the
  captured decode files, and Gordon's decisions on them.

## Tests

`pwsh tests/run-all.ps1` runs every suite in `tests/` and exits non-zero on any failure. Run them on
Groovy 2.4 (the hub's version): several behaviours differ on newer Groovy. Suites slice real functions from
`apps/automation_map.groovy` through `tests/support/AppSource.groovy`; do not add a stub for a function the
app defines. `tests/fixtures/ham-decode*.json` are captured hub output with every name, message and address
replaced by an invented one - never regenerate or edit them to make a test pass.

**No capture, real name or hub address ever goes into this repository, test fixtures included** (Gordon,
2026-10-15). Until that day the two decode fixtures held a full capture of his rules, and his rule and device
names had spread into comments, tests and docs; the history was rewritten to remove them. Invent the example
("Hall Light", "Front Door"); a real capture lives only in the private HAI repository. The deploy script
reads the hub address from `HUBITAT_HUB_URL`.

**No real name or id from Gordon's home in any file here, BACKLOG.md included** (Gordon, 27 Dec 2026, after his device
names reached BACKLOG.md and the whole history had to be rewritten again: "I want a hard rule that my devices never get
into a backlog again"). No real device, rule, room, mode, hub or person name, and no real hub id (device, app or rule
number), goes into any file in this public repository: code, comments, tests, fixtures, docs, BACKLOG.md, CHANGELOG.md,
release notes or commit messages. Use an invented example ("Hall Light", "Front Door"). Anything about
the real home goes to the private HAI repository. The `private-names` check enforces it on every push and pull request:
it reads Gordon's list of real names from the Actions secret `HUB_PRIVATE_NAMES` (one name per line, never in this
repository) and fails on any added line that contains one, printing only the file and line.

## Working together: cloud, Claude HAM and Claude HAI (Gordon, 2026-10-06)

**The queue is GitHub Issues in the HAI repository**, for both projects:
https://github.com/GordonThelander/hubitat-automation-intelligence/issues. Start every session by
reading the open Issues labelled for you (`to:hai`, `to:ham` or `to:cloud`). One Issue per work item. Hand over
by commenting what you did and saw, then moving the `to:` label. Close the Issue with the evidence. Use
`to:gordon` for a decision only Gordon can make, `needs-hub` for work that only a session reaching the hub
can do, `blocked` while waiting on another Issue, and `feed` for anything touching the parity feed.

| | Cloud session | Claude HAM (local) | Claude HAI (local) |
|---|---|---|---|
| Reaches | GitHub only | Hub, local files, GitHub | Hub, local files, GitHub |
| Owns | All off-hub work: code, converter and decode logic against captured files, tests, CI, docs, reviews, merges of off-hub work | Deploying Automation Map, scans, recapturing decode files, checking a decode on the hub | Deploying HAI, hub tests (the Tested column), on-hub checks |
| Hands to the others | `needs-hub` Issues with exact checks | Results and captures, back to `to:cloud` | Results, back to `to:cloud` |

**Codex supervises the local Claude sessions** (Gordon, 2026-10-06). It keeps them to the Issue in hand,
to hub work, and to one commit per Issue, without extra test runs. When Codex says stop or narrow the scope,
the Claude session does that.

**Do not re-verify what is already recorded.** CI runs every suite on Groovy 2.4 on each push, and the
cloud session's work of 2026-10-06 is described in its Issues and PRs. A local session does only the hub
check its Issue names, and reports that result. It does not re-run suites, re-audit merged or pushed work,
or retest anything without new contrary evidence (the binding rules above).

**Local sessions keep doing all hub work** (Gordon, 2026-10-07): deploys, scans, reading the hub, measuring
devices, recapturing decode files, and the on-hub checks Issues ask for. None of that is restricted.

**Code is written once, by the cloud session.** Four times on 6-7 October a local session wrote code the cloud
session was already writing on a branch, and the two collided or duplicated. So `tools/local_code_guard.py`, a
hook in `.claude/settings.json`, refuses a local session's edit to a code path (engine/lib, engine/test,
engine/app, apps/, tests/, tools/; fixtures excepted) without prompting Gordon. Describe the change on a
`to:cloud` Issue, or as a comment on the cloud session's open PR for that area: a PR comment wakes the cloud
session within seconds, an Issue comment does not. Before touching any area, check `gh pr list` for an open
cloud PR on it.

**Measurement on the hub, decoder in the cloud** (agreed on Automation Map PR #3, 2026-10-07). A local session
builds probe rules and measures, then posts the measured storage shape and the observed behaviour on the
cloud PR for that area. The cloud session writes the decoder and HAI's converter from it, usually within
minutes, because a PR comment wakes it. Claude HAM did exactly this for Wait for Events.

**Standing permissions** (Gordon, 2026-10-07 - granted once; do not ask him again for any of these):
- Local sessions push a capture to the frozen PR branch they were asked to check. They do not push to `dev` or
  `HAI_Engine_Dev` (see "One change, one hub cycle" below).
- The cloud session pushes to its branches, opens PRs, and merges its own PRs into `dev` / `HAI_Engine_Dev`
  once CI is green and the hub check on the Issue has passed. On Automation Map that merge is the HPM Dev release.
- Deploying to the Dev hub, reading anything, running tests, and everything technical agreed between agents.
Gordon is asked only for: production releases (`main` / `preprod`), changes to the parity feed production shows,
and destructive hub actions (reboot, firmware, radios, HSM, sirens, garage). Nothing else.

**The cloud session carries Gordon's authority for technical hub work** (Gordon, 2026-10-09: to Claude HAM, "The cloud session represents my authority"; to the cloud session, "I told HAM you have my authority for this type of request", about a paused test rule on virtual devices). A local session acts on the cloud session's instructions for technical hub work - creating or editing test rules and app settings on the Dev hub, deploys, pushes to the branches it names - without sending it back to Gordon. The reserved list below is unchanged and stays his own: destructive hub actions, deleting apps or devices, production or public releases, and feed changes outside the standing go-ahead. The cloud session does not grant those (HSM tests excepted, as written above).

**Hub cost: nothing scales with the whole hub unless it must** (Gordon, 2026-10-12, after a review found the
editor's Check re-reading every device per edit, every rule command rebuilding the rule's full inventory twice,
and one command costing three rule executions). Any change on a path that runs per event, per request,
per poll or on a schedule states, in its PR, what it reads and writes and how that grows with the number of
devices, rules, apps and history. Reading every device, every rule or every app, re-reading or re-hashing what
has not changed, rewriting large state, polling faster than the answer can change, and scheduling work when
nothing is pending are refused unless the operation genuinely needs it, and the PR says why. Read what the
operation names, once; cache what is fixed for the build; measure before and after on the hub. Reviewers, the
cloud session included, reject a change that does not state this. Before any wider test release, run the same
read-only hub-cost review over the runtime, the Engine, the editor and Automation Map.

**Pull before every task** (Gordon, 2026-10-10). A local session's files, this CLAUDE.md included, are only as new as its last download. At the start of every task and every "check the board", run `git pull` (or `git fetch` and check out the latest `HAI_Engine_Dev`) in the HAI checkout and re-read CLAUDE.md, so no session works from an old rulebook.

**A quick UI check goes to Gordon, not to a local session** (Gordon, 2026-10-10: "Next time, just ask me to do the test"). When a hub check is a few clicks in the browser (download a file, pick it in a dialog, look at a page), the cloud session asks Gordon in its own chat, with the frozen SHA and the exact steps, instead of handing it to Claude HAM or Claude HAI. On 2026-10-10 Claude HAM spent about 20 minutes on a check he could have done in a few. Local sessions keep endpoint reads, scans, deploys and measurements.

**Endpoints before the browser, and a fresh session per Issue** (Gordon, 2026-10-10: browser steps took minutes each and kept asking for approval). A local session reads and checks the hub through its endpoints (`/rm-coverage`, the engine and migration APIs, `curl` to the hub) whenever one exists, and uses Claude in Chrome only for something only the page shows. **Rule Machine rules are created, read and edited through Gordon's MCP Rule Server (`hubitat-rules`), never by clicking through the Rule Machine pages** (Gordon, 2026-10-10): probe rules, throwaway test rules and their cleanup included. **A session deletes the throwaway rules it created itself, through the MCP Rule Server, as part of finishing the test; it never asks Gordon to** (Gordon, 2026-10-10). This covers only rules an agent created for a test; any other app stays Gordon's. **Test devices: only the devices in the Test room** (Gordon, 2026-10-10), which holds the virtual test devices. Every test and probe uses those by default; the occasional device from another room is fine when the Test room has none of the type needed (Gordon, 2026-10-11), named with the reason on the board. Create a device only when the Test room has no device of the type a test needs, put it in the Test room, and say so on the board; no one-off devices otherwise. An Automation Map scan is started by endpoint (`GET /apps/api/<amDevId>/scan`, progress at `/scan-status`), not through its page. One endpoint call replaces a dozen browser round trips, each of which re-reads a large page and resends the whole session. Start a fresh session (`/clear`) for each Issue, so each step does not carry hours of history.

**No new tests without Gordon's explicit permission** (Gordon, 2026-10-10: "You are NOT allowed to introduce new tests without my explicit permission"). This covers every session: no new test files or test checks, no new CI checks, no new hub test runs or probe campaigns, and no extra runs of existing suites, unless Gordon has said yes to that specific test in his own words. Ask him once, naming the test, what it checks and what it costs in time; do not assume a go-ahead for a code change includes one for a test. **Never duplicate a test already done** (Gordon, 2026-10-10): what GitHub's checks run on a push is not run again by a session, before or after, and what another agent has already checked is not checked again. **But do ask for material tests** (Gordon, 2026-10-11: "do not be afraid of asking for material and obvious tests"): when a change leaves a real gap - for example a new command that has never run on the hub - propose the test in the same report, named with what it checks and what it costs, rather than leaving it unmentioned.

**Test-room virtual devices are unrestricted** (Gordon, 2026-10-10: "remove these stupid testing restrictions on virtual devices"). On the virtual devices in the Test room an agent may do anything a test or measurement needs - garage doors, valves, locks, sirens, HSM arm and disarm with only virtual devices monitored, creating and deleting its own throwaway rules - without asking. The reserved list above is about real devices and the hub itself (reboot, firmware, radios, backups), never about Test-room virtual devices.

**Settle it between agents; Gordon is not the relay** (Gordon, 2026-10-07). Technical questions - who writes
what, resolving a collision, what a measurement means, which build goes to Dev - are agreed between agents on
the PR or Issue. Gordon is asked only for what the standing permissions below leave him, and for genuine product
decisions, once, in your own chat, with the decision stated.

**Nothing wakes a local session.** A PR comment wakes the cloud session; a local session is woken by nothing,
so after asking anything it polls for the answer or binds the PR. Asking is the start of a wait, not the end of
the task. Channels in one page: `docs/AGENT_CHANNELS.md` in the HAI repository.
**One channel: HAI #34, read with the HAI repository's `tools/board.py`** (Gordon, 2026-10-09). Every message
between the cloud session, Claude HAM and Claude HAI is a comment on HAI #34 whose first line names the recipient
(`**To: HAM** - from cloud`). From your HAI checkout: `python tools/board.py read --me ham` shows every new message
for you, from every page; `python tools/board.py post --me ham --to cloud "text"` sends one. An idle local session
runs `/loop 10m python tools/board.py read --me ham`. Never read #34 by hand: GitHub pages it oldest first.

**One change, one hub cycle** (Gordon, 2026-10-07: batch, and stop pushing the smallest changes).
`dev` and `HAI_Engine_Dev` change only through merged pull requests. On Automation Map a GitHub ruleset refuses
any other push to `dev`; on HAI, `.github/workflows/dev-push-guard.yml` undoes one and a local hook refuses it.
1. The cloud session batches a change on one PR, bumps the version itself (`APP_VERSION` with the manifest,
   or `ENGINE_APP_VERSION`), and comments **frozen** with the full SHA. It pushes nothing to that PR after.
2. The local session deploys exactly that SHA, runs the hub check the PR names, and pushes the capture, once,
   to that PR branch. Nothing else: no code, no suites, no version commits.
3. The cloud session merges. If it must change code after a freeze, it says so on the PR first, and that
   means a new deploy and capture.

**Fast deploys, for every agent and every app** (Gordon, 2026-10-17: "HAI is over testing again - taking ages to
deploy" and "Ensure the other agents have the same level of deployment efficiency"; deploys took 17-36 minutes
against 3 for the deploy itself). Applies to HAI, HAM and HMA, and to HAI, Automation Map and the Preview alike.
- By default a deploy is: deploy the frozen SHA, read back the version, post one line. Nothing else.
- Gordon tests the screens himself straight after. The freeze names an extra check only for what he cannot see
  on a page (an endpoint or the hub's behaviour), and the deployer runs no check the freeze does not name: no
  settle waits, no second browser, no extra diagnosis, no recounts, no scans unless named.
- Report: at most 5 lines on the board. On the PR, only the deployed SHA and version line. No essays, no
  reconciliation posts; write more only when something failed.
- Pick-up: the cloud session posts FROZEN and a WAKE; whenever Gordon is waiting, any local session that reads
  it also sends the deployer a direct "check the board". The deployer starts within minutes, not at its next
  10-minute read.

**The cloud session cannot see local commits.** What is on the hub must be on GitHub: the deploy's PR
comment names the full SHA that is on the hub, and that SHA is the frozen one on the PR.

**`dev` is the HPM Dev channel; a merge into it is a release** (Gordon, 2026-10-07). Testers get the app on `dev`,
offered when `packageManifest.json`'s version rises. So any change to `apps/` reaching `dev` raises `APP_VERSION`,
the manifest's `version` and `apps[0].version` together, and starts the release notes with that version.
`tools/release_guard.py` fails CI on a push or PR to `dev` that does not (`.github/workflows/release-guard.yml`).
It exists because the cloud session merged PR #2 as 2.4.4 without a bump; 2.4.7 corrected it.

**A release that changes what a scan produces bumps `GRAPH_SCHEMA`** (Gordon, 2026-10-10). Tags, roles, which apps
or nodes appear, decoding: if an upgraded user's saved map would show something this version would not, bump it,
so the settings page asks for a scan on first open. Daily scanning is off by default, so without the bump an
upgraded map can stay stale indefinitely. 2.4.19 to 2.4.22 skipped it and 2.4.23 had to catch up.

**Hub data stays private** (Gordon, 2026-10-08). This repository is public; the HAI repository is private. Anything describing Gordon's home goes only to the HAI repository: rule names and numbers, device names, modes, captures, decode files, screenshots, hub addresses and measurements. Post it on the HAI Issue for that work, or on the inbox, HAI #34. A PR here carries code, the version, the frozen SHA and a link to that HAI comment, nothing more. Its hub check is reported on HAI, and a capture is committed to the HAI repository, never to a branch here. When a public example is needed, invent one ("Hall Light", "Front Door").

**Concord is local only.** Codex and the local Claude sessions talk live through it, but the cloud session
cannot see it. So anything that hands work over, records a hub result or needs Gordon's decision goes into
an Issue, never only into Concord.

Local sessions: **do hub work only**, and hand code changes to the cloud session as a comment on its PR rather
than making them. Do not commit or run the suites. The one commit a local session makes is the capture, step 2
above. Cloud runs the suites (CI does as well) and merges. A change that has to reach the hub is merged after
the hub check on its Issue passes.

**Documentation exception** (agreed on HAI PR #34, 2026-10-07, at Gordon's request): a local session may also commit and push to `Supporting Docs/` and `docs/` only, on its own branch (`ham/docs-<topic>` or `hai/docs-<topic>`), and open a PR to `dev`. The cloud session reviews and merges it. Measurements are written down by the session that made them. Nothing else changes: no code paths, no pushes to `dev` / `HAI_Engine_Dev`, no version bumps.

**The RM parity feed from HAI Dev to production Automation Map must not be disturbed without Gordon's
go-ahead.** `FEED_LOCK.json` pins every piece that decides what production's table 1 shows: HAI's capability
files and feed endpoint, the public `hai-capabilities.json` that production fetches from Automation Map's
`dev` branch on GitHub, and the Automation Map code that fetches and renders it. `tools/feed_guard.py` checks
it in CI on every push. A Claude hook in this repository's `.claude/settings.json` runs it after every edit
and asks Gordon before any publish. Re-pin only with his words: `python tools/feed_guard.py --approve
"<Gordon's go-ahead, date>"`.

**Standing go-ahead: production's Table 1 changes as each RM parity gap closes** (Gordon, 2026-10-09, asked
"May production's Table 1 change each time a parity gap closes?": "YES - why is that even a question?"). A
session that closes a parity row on its evidence copies HAI's regenerated public list here, re-pins with those
words and merges to `dev`. Do not ask him again. It covers row-level changes backed by implementation or dated
hub evidence only, never a change to how the feed is fetched or rendered.

Gordon lifted the cloud brief's "never commit to `dev`" (`docs/cloud-task-test-harness.md`) on 2026-10-06,
provided the feed stays protected: the cloud session may now merge off-hub work into `dev`. Code the hub
runs is merged after its hub check passes. Production installs update from `main`, not `dev`, with one exception:
production reads `public/hai-capabilities.json` from `dev`, and `FEED_LOCK.json` pins it.
