# Automation Map AI Export Specification

**Status:** implemented contract  
**Export schema:** 13 (see sections 18-28 for the schema 4/5/6/7/8/9/10/11/12/13 deltas; sections 1-17
describe schema 3, the original baseline)  
**First conforming app version:** Automation Map 1.9.6  
**Default filename:** `HAM Export for <hub name> on DD-MMM-YYYY at HH-MM-SS.txt`. The filename uses only Windows-safe characters; the file contents remain JSON.

This document specifies the JSON file produced by **AI friendly export**. The file is intended for
an AI assistant, analysis program, documentation generator, or future MCP server. It is a
static configuration snapshot, not a command interface and not live device state.

The embedded `schema` and `limitations` fields in every export remain the portable,
self-describing version of this document. If this document and an export disagree, a consumer
must follow the export's own `exportSchemaVersion` and embedded description.

## 1. Goals

The format must:

- describe the hub's known devices, installed apps, external dependencies, Hub Variables and
  relationships without exposing raw Hubitat application state;
- use stable IDs for joins because display names are not guaranteed to be unique;
- distinguish a complete scan from a failed scan or one that completed with unreadable items;
- represent uncertainty honestly instead of guessing which same-named object a flow step
  references;
- include enough orientation for an AI to interpret the file without repository access;
- remain read-only: nothing in the export authorizes or describes a device command endpoint.

## 2. Non-goals

The export does not contain:

- current device attribute values or event history;
- credentials, access tokens, raw `appSettings`, or raw application state;
- executable automation code;
- complete flow decoding for every Hubitat automation engine;
- proof that an automation behaved a certain way at runtime;
- an API key, AI provider configuration, MCP transport, or permission to control the hub.

## 3. Privacy classification

Treat the file as **sensitive household configuration data**. Device, room, rule and app names
can disclose occupancy patterns, security equipment and the physical layout of a home.

Before sharing the file, the user should review where it is going and whether that AI service
retains prompts or uploaded files. A future MCP integration must preserve this explicit user
boundary and must not silently send the export to an external model.

## 4. Versioning

Two independent versions appear at the root:

- `exportSchemaVersion` describes this external JSON contract.
- `graphSchemaVersion` describes the app's internally cached graph shape from which the export
  was built.

Consumers must branch on `exportSchemaVersion`, not `generatedBy`. A consumer that does not
support the supplied schema version must stop with a clear compatibility error rather than
silently interpreting fields using an older contract.

Within a schema version:

- new optional fields may be added;
- enum expansion should be treated as possible;
- existing field meaning, ID prefixes and null semantics must not change.

A breaking change requires a new `exportSchemaVersion`.

### File shape and absent fields (v2.4.71)
From v2.4.71 (schema 14, additive): `fromName` and `toName` are written only when that id is not in the file's node lists (the value is then the id itself); otherwise look the id up. Throughout the file, a field whose value is null is left out, and an absent field means `null`. Empty arrays, objects and strings are still written, so `null` (could not be read) stays distinct from empty (none), as section 13 requires. The one exception is inside `ruleFlows`, where empty strings, arrays and objects are also left out and an absent one means none (a step's `cond`, `ruleTargets` and `references`). The file has one line per top-level key and per element of each top-level array. `summary` adds `edgeCountByRelationship`, `appCountByStatus` and `commandingAppCountByDevice` (distinct apps with an `action` edge to each device, keyed by device id).

## 5. Root object

| Field | Type | Required | Meaning |
| --- | --- | --- | --- |
| `about` | string | yes | Plain-language orientation for the consumer. |
| `generatedAt` | ISO-8601 string | yes | When the browser generated this file. |
| `generatedBy` | string | yes | Automation Map version that generated it. |
| `exportSchemaVersion` | integer | yes | External export contract version; `14` as of v2.3.2 (see sections 18-28). Schema-3 files remain valid under section 4's compatibility rule; this app no longer generates them. |
| `rmConstructVocabularyVersion` | integer | yes | Version of Rule Machine construct token spelling and meaning; `1` as of v2.4.3. |
| `rmConstructVocabulary` | object | yes | Definitions for opaque Rule Machine construct tokens; see section 30.4. |
| `graphSchemaVersion` | integer | yes | Internal graph version used for the snapshot. |
| `scan` | object | yes | Provenance and completeness of the underlying scan. |
| `summary` | object | yes | Convenience counts; arrays remain authoritative. |
| `limitations` | string[] | yes | Known structural or generation-time gaps. |
| `recommendedAiBehaviour` | string[] | yes | How an AI reading this file should behave - both what it may claim (section 15) and how a response should be structured (section 15, "Response shape"). |
| `insightGuidance` | object | yes | Deterministic plain-language interpretation shared with the on-hub Insights panel: category purpose and priority plus meaning, normal-case caveats and next checks for each finding type. |
| `privacyNote` | string | yes | Reminder that the file contains household data. |
| `schema` | object | yes | Self-contained field explanations for an AI. |
| `devices` | object[] | yes | Known device nodes. |
| `apps` | object[] | yes | Known app/rule nodes; Rule Machine entries whose extraction ran also carry `rmConstructs`, even when no decoded flow exists. |
| `externalSystems` | object[] | yes | External dependency nodes drawn on the map. |
| `hubVariables` | object[] | yes | As of schema 4 (v2.0.14): the hub's own authoritative Hub Variable inventory, reconciled with decoded rule references. Under schema 3 this held only variables found via decoded rule references (see section 18). |
| `edges` | object[] | yes | Relationships between nodes. |
| `ruleFlows` | object[] | yes | Decoded rule logic where supported. |
| `insights` | object | yes | Precomputed findings. |
| `externalSystemDeclarations` | object[] or absent | yes | User declarations, or absent (meaning `null`) if the auxiliary fetch failed. |
| `deviceIconOverrides` | object[] or absent | yes | Non-default icon choices/notes, or absent (meaning `null`) if the auxiliary fetch failed. |

Unknown root fields must be ignored unless the consumer explicitly supports them.

## 6. IDs and joins

IDs are strings and are the only authoritative join keys.

| Prefix | Node type | Example |
| --- | --- | --- |
| `d` | device | `d2999` |
| `a` | app or rule | `a2276` |
| `x` | external system | implementation-generated |
| `v` | Hub Variable | implementation-generated |

Names are supplied for readability and may be duplicated or changed. Consumers must never
join objects by name when an ID is available.

The union of `devices[].id`, `apps[].id`, `externalSystems[].id` and `hubVariables[].id`
forms the node-ID namespace. IDs must be unique across that union. Every `edges[].fromId` and
`edges[].toId` must resolve within it.

## 7. Scan provenance and completeness

`scan` has this shape:

```json
{
  "lastScanCompletedAt": "2026-08-16T23:36:28.269Z",
  "lastScanError": null,
  "status": "complete",
  "appsUnreadable": 0,
  "devicesUnreadable": 0
}
```

`status` is authoritative:

- `complete`: no top-level scan failure and both unreadable counts are zero.
- `complete-with-gaps`: the scan finished, but one or more apps/devices could not be read and
  may be absent or incomplete.
- `failed`: the scan aborted; `lastScanError` should explain why. Data may reflect an older or
  unusable snapshot and must not be presented as a complete current map.

An AI should state the scan status before making claims about completeness. It must not turn
`complete-with-gaps` into “complete” or infer that an absent item does not exist.

`generatedAt` is not the scan time. It is normal for it to be later than
`scan.lastScanCompletedAt`.

## 8. Node records

### 8.1 Devices

```json
{
  "id": "d2999",
  "name": "Back Door Light",
  "room": "Back Door",
  "iconCategory": "lighting",
  "capabilities": ["Actuator", "Light", "Switch"]
}
```

- `room` may be `null`.
- `iconCategory` is a best guess and may be `unknown`.
- `capabilities` is the raw capability-name list used for classification; it may be `null` if
  the auxiliary device metadata was unavailable or raced a rescan.
- `iconCategory: "connector"` (schema 4, v2.0.14) usually means a Hub Variable Connector device -
  see section 18.1's `connector` field for how to find the variable it belongs to. **One confirmed
  exception:** Hubitat also creates its own single parent device, typically named "Variable
  Connectors," that manages every per-variable Connector on the hub. The same detection rule
  classifies it `"connector"` too, but no `hubVariables[]` entry links to it and no
  `synchronizedWith` edge names it - it is not synchronized with one specific variable. Do not
  assume every `"connector"` device resolves to exactly one `hubVariables[]` entry.

### 8.2 Apps

```json
{
  "id": "a2276",
  "name": "Kitchen Lights App (Rule-5.1)",
  "appType": "Rule-5.1",
  "status": "active",
  "parentId": "a487",
  "childIds": [],
  "hasDecodedFlow": true
}
```

`status` is one of:

- `active`
- `paused-or-disabled`
- `inert`
- `unscanned`
- `unreadable`
- `deleted-but-referenced`

`hasDecodedFlow: false` does not mean the app is faulty. It may not be a rule, or it may use
an engine whose internal rule structure Automation Map cannot decode.

`parentId` is nullable. Parent/child relationships must be symmetric: if app A lists B in
`childIds`, B should identify A as `parentId`.

### 8.3 External systems

```json
{ "id": "x...", "name": "Example Cloud", "kind": "internet" }
```

These are dependency nodes actually drawn on the map. They may come from the shared registry
or user declarations. They are not the same collection as `externalSystemDeclarations`.

### 8.4 Hub Variables

```json
{ "id": "v...", "name": "LoadCount" }
```

Schema-3 shape, shown for reference against existing schema-3 files. As of schema 4 (v2.0.14,
this app's current output) the record carries several more fields and the array's meaning changes
from "referenced by a decoded rule" to "the hub's own authoritative inventory, reconciled with
decoded references" - see section 18.1 for the current shape and section 7/18.2 for how to read
completeness. The schema-3 caveat below still describes what schema-3 files (not this app's
current output) guarantee: only variables discovered through supported Rule Machine decoding are
represented; absence does not prove that no rule engine uses the variable.

## 9. Edges

```json
{
  "fromId": "a2276",
  "fromName": "Kitchen Lights App (Rule-5.1)",
  "toId": "d2999",
  "toName": "Back Door Light",
  "relationship": "action",
  "stateful": true
}
```

`fromName` and `toName` are convenience copies. Join on IDs.


Relationship vocabulary:

| Relationship | Meaning |
| --- | --- |
| `trigger` | App listens to a device event. |
| `constraint` | Device condition or required expression gates the app. |
| `monitor` | App reads device state but does not command it. |
| `action` | App can command the device. |
| `exposed` | Device is published to an external system. |
| `owns` | App created/owns the device. |
| `depends` | App depends on an external system. |
| `write` | Rule writes a Hub Variable. |
| `read` | Rule reads a Hub Variable. |
| `runs` | Rule runs another rule's actions. |
| `cancelTimedActions` | Rule cancels another rule's timed actions. |
| `setspb` | Rule changes another rule's Private Boolean. |
| `pauseResume` | Rule pauses or resumes another rule. |

`stateful` is meaningful only when `relationship` is `action`:

- `true`: the app can leave the device in a lasting state, such as on/off/level.
- `false`: the action is momentary or not classified as lasting.
- `null`: the concept does not apply to this relationship type.

## 10. Rule flows

Each record is keyed by app ID, never app name:

```json
{
  "appId": "a2988",
  "appName": "Example Rule (Rule-5.1)",
  "engine": "Rule-5.1",
  "steps": []
}
```

Step fields such as `kind`, `label`, `cond`, `ctrl`, `selfTarget` and `ruleTargets` reflect
the decoder's reconstructed control flow. Some control steps legitimately have an empty
label or condition.

The normalized `references` array is the consumer-safe way to interpret names embedded in a
flow step:

```json
{ "type": "device", "id": "d2999", "name": "Back Door Light" }
```

`type` is one of:

- `device`: uniquely resolved device ID.
- `app`: uniquely resolved app ID.
- `self`: “This Rule”; ID is the owning `appId`.
- `ambiguous`: name matched multiple nodes; `id` is `null` and `candidateIds` lists every
  candidate. Consumers must not guess.
- `unresolved`: name matched nothing; `id` is `null`. This may be stale, renamed, deleted, or
  a decoder limitation.

`ruleTargets`, when present, contains explicit `{id, name}` app references reconstructed from
Rule Machine's stored target IDs.

## 11. Insights

`insights` contains:

- `contested`: devices for which multiple apps have stateful action edges;
- `unreferencedDevices`: devices with no mapped incoming relationship;
- `inertApps`: installed apps with no device or rule relationship, including a reason;
- `brokenRuleReferences`: deleted rule targets and the rules still referencing them.
- `haiRuleContainers` (2.4.15, HAI Issue #44): HAI Rule Container child apps judged by their own
  saved state, never their name. `withoutRule` lists containers whose state holds no rule id and
  nothing staged and which have no event subscriptions. `nameStateMismatches` lists containers
  whose name disagrees with that state (`named-as-rule-without-rule`: named `[HAI] ...` with no
  rule; `placeholder-name-with-rule`: still the `HAI rule <id>` placeholder while holding one),
  each with `defectIn: "HAI"`. `couldNotCheck` lists containers whose state could not be read or
  was not in the expected shape, with the reason, and `appsOfUnknownType` counts apps the scan
  could not read at all, any of which may be a container. An empty `withoutRule` is a clean result
  only when both of those are empty too. `checkedCount` is the number actually judged, and
  `summary.haiRuleContainerWithoutRuleCount` equals `withoutRule.length`.

These are precomputed conveniences, not additional source facts. A conforming consumer may
recalculate them from nodes and edges and should report a mismatch as a validation warning.

`insightGuidance` is the interpretation catalogue for those facts. `categories` provides a label,
summary and recommended next step for each presentation group. `findings` provides `meaning`, an
optional `normal` caveat and `next` investigation guidance for each supported finding type. It is
advisory and does not authorise a consumer to change the hub. The Automation Map UI and export use
the same catalogue so their explanations cannot drift independently.

## 12. Summary invariants

Every summary count must equal the corresponding array length:

- `deviceCount` = `devices.length`
- `appCount` = `apps.length`
- `externalSystemCount` = `externalSystems.length`
- `hubVariableCount` = `hubVariables.length`
- `edgeCount` = `edges.length`
- `decodedRuleFlowCount` = `ruleFlows.length`
- insight counts = their corresponding `insights` array lengths

The arrays are authoritative if a mismatch is encountered.

## 13. Auxiliary-data null semantics

`externalSystemDeclarations` and `deviceIconOverrides` distinguish these cases:

- `[]`: the endpoint was reached and there were no saved records.
- non-empty array: the endpoint was reached and returned records.
- `null` (from v2.4.71, the field is absent): the browser could not obtain that auxiliary dataset while exporting.

When either field is `null`, `limitations` must contain a generation-time warning. An AI must
not describe `null` as “none configured.”

## 14. Minimum consumer validation

Before analysis, a consumer should:

1. Parse the file as JSON and verify the root is an object.
2. Check that `exportSchemaVersion` is supported.
3. Report `scan.status`, unreadable counts and `limitations`.
4. Verify node IDs are unique across all node arrays.
5. Verify every edge endpoint exists.
6. Verify every `ruleFlows[].appId` exists in `apps`.
7. Verify resolved flow references exist and do not resolve ambiguous/unresolved references
   by guesswork.
8. Compare `summary` with actual array lengths.
9. Respect `null` versus empty-array semantics for auxiliary data.

## 15. Recommended AI behaviour

An AI consuming the file should:

- identify the export and scan versions first;
- distinguish observed configuration facts from inferences;
- cite node IDs alongside names when ambiguity matters;
- qualify conclusions when the scan has gaps or a relevant engine is not decoded;
- use `edges` for topology and `ruleFlows` for supported step-by-step logic;
- avoid claiming that static configuration proves runtime causality;
- highlight broken references and contested devices as findings, not automatically as errors;
- never invent a missing link solely because two names look similar.

### Tone

Found live, on a real export: a receiving AI turned `contestedDeviceCount: 30` into a menu
item reading as "devices multiple automations can leave in conflicting states" - technically
compliant with the bullet above (a finding, not an outright claim of error) but still alarming
enough that the user's actual reaction was that the hub sounded like it was in a bad state. On
that same hub, the contested devices were mostly lights with four to six perfectly ordinary
rules each (motion, time-of-day, manual override) - ordinary automation design at that scale,
not evidence of anything wrong. "Not automatically an error" was not a strong enough
instruction on its own to prevent that framing:

- **A hub with dozens of rules and hundreds of devices will always show some contested
  devices and inert apps, as a normal by-product of scale.** Do not present a raw count as
  evidence the hub is in a bad state.
- **Avoid adversarial words - fighting, broken as an unqualified judgment, conflict - for
  anything the export itself does not use that word for.** State the plain mechanism instead
  (the last app to run decides the outcome) and let the user judge whether it is intentional.
- **State a count in proportion to the whole** - "30 of 194 devices", not a bare "30 devices"
  - so the user can judge scale themselves rather than be primed by an isolated number.

### Response shape

The above governs what the AI may claim. This governs how it should structure a response,
so a first reply reads as understood and actionable rather than a report dumped at the user:

- **Open with a short plain-language summary of what was understood** - device/app counts,
  scan completeness, and two or three *specific* named apps or devices as evidence the file
  was actually read, not a templated response. This is what lets the user catch a misreading
  before it propagates into everything that follows, rather than three paragraphs in.
- **Say what was found before saying what to do about it.** Keep findings and recommendations
  in visibly separate sections rather than blended into one paragraph.
- **Surface scan-quality caveats in the summary, not buried later.** If `scan.status` is
  `complete-with-gaps`, or a finding rests on an `unresolved`/`ambiguous` flow reference, say so
  before presenting anything built on top of it, not as a footnote after the fact.
- **When more than one thing is worth pursuing, offer it as a short menu and stop** - 2 to 5
  options, one line each on why it might matter, then ask which to go into. Do not silently
  pick one and go deep unprompted - unless the user's request or the evidence itself makes the
  next investigation unambiguous, in which case proceed with it directly rather than forcing an
  unnecessary choice.
- **When the user's own request is broad or vague** ("help me with my automations"), the first
  reply should itself be that options menu - what kind of help: audit for conflicts, find
  unused capability, explain a specific rule - rather than guessing scope.
- **Every option offered must read as investigate or explain, never as an action taken or
  promised.** "Check whether this conflict is intentional" is fine; "I'll fix this rule" is
  not - nothing about this export authorises any change to the hub, and no response should
  imply otherwise.

## 16. Future MCP bridge

The export is the interchange contract for a possible MCP integration. An MCP server could
load or obtain this same schema and expose read-only resources/tools such as:

- hub summary and scan quality;
- lookup by device/app ID or name;
- neighbours and dependency paths;
- decoded rule explanation;
- contested-device and broken-reference findings.

MCP does not require the Hubitat app itself to host an AI model. A local or hosted bridge may
serve this data to an AI client, but authentication, consent, transport, refresh policy and
data retention are separate design decisions. Device-control tools through Maker API are a
different security scope and must not be implied by this read-only export specification.

## 17. Conformance evidence

The schema-3 export generated on 2026-08-17 from Automation Map 1.9.6 was validated with:

- valid JSON and expected root fields;
- `scan.status: complete`, zero unreadable apps/devices;
- summary counts matching all arrays;
- globally unique node IDs;
- every edge endpoint resolving;
- every rule flow resolving to an app;
- symmetric app parent/child relationships;
- resolved flow references and explicit rule targets pointing to valid IDs;
- auxiliary empty arrays distinguished correctly from fetch failure (`null`).

This evidence validates that sample and the implemented contract; it is not a substitute for
running the minimum consumer validation on every future export.

## 18. Schema 4 (v2.0.14) delta

Everything in sections 1-17 above describes schema 3 except where a section explicitly points
here. This section is the complete, precise delta - implemented in v2.0.14 and deployed to the dev hub 2026-08-26. Full design rationale is in
`Supporting Docs/hub_variable_first_class_spec.md` (the parent design) and
`Supporting Docs/hub_variable_v2014_implementation_spec.md` (this release's scope).

Not a dual-export mode: this app generates schema 4 only. Schema-3 files already on disk remain
valid and interpretable under section 4's compatibility rule - a consumer must not assume a
schema-3 `hubVariables` array is a complete inventory, since schema 3 never claimed to be one.

### 18.1 `hubVariables[]` - authoritative inventory, not just referenced variables

```json
{
  "id": "v...",
  "name": "LoadCount",
  "variableType": "Number",
  "identitySource": "hub-inventory",
  "connector": { "deviceId": "d...", "connectorType": "Switch" },
  "currentValue": null
}
```

| Field | Type | Meaning |
| --- | --- | --- |
| `variableType` | string or null | `Number`, `Decimal`, `String`, `Boolean`, `DateTime`, or `null` if the platform's reported type spelling was not recognized. |
| `identitySource` | enum | `hub-inventory` (confirmed against the hub's own authoritative Hub Variable list this scan) or `reference-derived` (found only via a decoded rule reference; a weaker guarantee - see section 7 for how to read `scan.hubVariableInventory.status`). |
| `connector` | object or null | `{deviceId, connectorType}` whenever the hub itself reports a linked Connector device for this variable; `null` when it reports none. **Revised from the original design, and revised again in schema 7:** a resolvable `deviceId` is
trusted directly from the hub rather than requiring independent confirmation (confirmed acceptable
against live hub data), because Connector devices were originally believed not to appear in the
same bulk device-enumeration the rest of `devices[]` is built from. That premise turned out to be
wrong, not just incomplete: `/hub2/devicesList` does include them, nested inside a parent entry's
own `children` array rather than as a top-level sibling (see section 21) - the schema-4/5/6
discovery code simply never read that far into the response. As of schema 7, bulk discovery
finds a Connector device the same way it finds any other device-owned component, so `room`/
`capabilities` resolve to real data in the normal case; they are still `null` only in the narrower
case every other device already tolerates (this device genuinely absent from the fetch that
supplied room/capabilities for this scan - section 8.1), not as an expected default for Connectors
specifically the way earlier schemas described. `connector.deviceId` always resolves in
`devices[].id`. `connectorType` is the device's own reported type when independent discovery did find it, otherwise the projected Connector attribute label Hubitat itself reports (observed live: `"Variable"`, `"Humidity"`) - not necessarily the underlying driver's name. There is no `unresolvedConnectors` finding (see 18.4): trusting the reported `deviceId` unconditionally means no code path can fail to resolve one. The one gap this leaves - a Connector manually deleted out from under its variable, bypassing the normal remove-connector flow - is documented as export prose in `limitations`, not as a structured field, since no code path can currently populate one. |
| `currentValue` | JSON scalar or null | Always `null` in this release. No opt-in value export exists yet. |

`identitySource: "hub-inventory"` means every variable the hub itself reports appears here, even
one no decoded rule references at all (see `insights.hubVariables.noDecodedUsage`, 18.4) - the
inverse of schema 3, where absence from any decoded reference meant absence from this array
entirely.

### 18.2 `scan` additions - inventory completeness, kept separate from relationship completeness

```json
{
  "hubVariableInventory": { "status": "complete", "error": null, "count": 3, "source": "authoritative-hub-inventory" },
  "hubVariableRelationships": { "status": "partial", "supportedEngines": ["Rule Machine 5.1"], "limitations": [ "..." ] }
}
```

`hubVariableInventory.status` is `complete`, `complete-with-gaps`, `failed`, or `not-supported` -
independent of the top-level `scan.status` above, which describes app/device scanning only. A
consumer must not assume one implies the other. When `hubVariableInventory.status` is not
`complete`, expect `identitySource: "reference-derived"` entries in `hubVariables[]` instead of
`"hub-inventory"` ones (section 18.1) - the fallback described in section 12 of the parent spec:
existing reference-derived nodes still appear, but completeness is not claimed.

`hubVariableRelationships` is unchanged in shape from what section 7's schema-3 provenance
already implied informally; it is now explicit and versioned.

### 18.3 `edges[]` additions

```json
{ "usageRole": "unknown-read", "writeSource": { "kind": "deviceAttribute", "deviceId": "d...", "attribute": "temperature" } }
```

Both fields are present (nullable) on every edge, added alongside the existing fields from
section 9.

- `usageRole` - populated only on a proven Hub Variable `read` edge. This release always emits
  `"unknown-read"`: a read was proven, but this app does not yet classify the narrower
  trigger/condition/action-input/text-substitution role. Prefer `unknown-read` over guessing - do
  not treat its presence as meaning "this edge's role is unknown/broken"; it means exactly what it
  says, a proven read whose sub-classification is not yet built.
- `writeSource` - populated only on a Hub Variable `write` edge whose source device attribute
  resolved to a real, authoritative device ID (never joined by display label - see section 6). A
  write edge with no `writeSource` may still have a device-attribute source that simply could not
  be resolved to an ID; absence is not proof the write has no such source.
- `synchronizedWith` - a new `relationship` value (joins the enum in section 9): a Hub Variable
  node to its Connector device node, structural and bidirectional in meaning. It is not a
  read/write/trigger/action and must not be counted as device control or fed into any
  action-based/contested-device calculation.

### 18.4 `insights.hubVariables` - new findings object

```json
{
  "noDecodedUsage": [ { "id": "v...", "name": "..." } ],
  "readersWithoutDecodedWriter": [ { "id": "v...", "name": "..." } ],
  "writersWithoutDecodedReader": [ { "id": "v...", "name": "..." } ],
  "multipleWriters": [ { "variable": { "id": "v...", "name": "..." }, "writers": [ { "id": "a...", "name": "..." } ] } ],
  "unresolvedReferences": [ { "name": "...", "kind": "write", "referencedBy": { "id": "a...", "name": "..." } } ]
}
```

Every finding is a neutral observation, not a fault claim (see sections 15-16's tone guidance,
which applies identically here):

- `noDecodedUsage` - no decoded reader or writer at all. May simply be unused, or used by an app
  engine this export cannot decode (section 18.2's `hubVariableRelationships.limitations`).
- `readersWithoutDecodedWriter` / `writersWithoutDecodedReader` - may be set manually, externally,
  or by an undecoded app; or no longer needed. Not evidence of misconfiguration by itself.
- `multipleWriters` - shared state with more than one writer. Static configuration proves shared
  writers, not simultaneous execution - never call this a race condition.
- `unresolvedReferences` - a proven structured reference (never an unconfirmed free-text
  candidate) to a name absent from a `complete` authoritative inventory. The rule may reference a
  renamed or deleted variable, or inventory may have been incomplete for this scan
  (`scan.hubVariableInventory.status`) - check that before concluding the reference is stale.

There is no `unresolvedConnectors` finding here, unlike the original design this schema shipped
against. **Removed after review:** trusting a reported Connector `deviceId`
unconditionally (see the `connector` field note in 18.1) means no code path can ever fail to
resolve one, so a permanently-unreachable field was removed from the schema rather than shipped.
The one gap this trust decision leaves - a Connector deleted out from under its variable, bypassing
the normal remove-connector flow, rendering indistinguishably from a real one - is documented only
as export prose (`limitations`), not as a structured field a consumer could rely on to detect it.

### 18.5 What did not change

No baseline-comparator behaviour changed in this release. No current-value export exists.
`about`, `privacyNote`, and the rest of the root object are unchanged from section 5 except where
noted above. Section 15's recommended-AI-behaviour guidance applies to Hub Variable findings with
no modification - the Hub-Variable-specific tone notes in section 18.4 above are elaborations of
that same guidance, not exceptions to it.

## 19. Schema 5 (v2.1.4, Gate C) delta

Rule Machine can reference a **Local Variable** (scoped to one rule) using stored configuration
indistinguishable, in general, from a Hub Variable reference. Schema 4 treated every such
reference as a Hub Variable candidate. Schema 5 correctly separates the two instead of guessing,
and reports a reference this export cannot confirm either way as unresolved rather than emitting a
weaker-guarantee Hub Variable node. Design record: `Supporting Docs/
local_hub_variable_identity_proposal.md`.

This section covers concise deltas only - see the live export's own embedded `schema.limitations`
array for the exact current wording, which is authoritative if this document and an export ever
disagree (section 4).

### 19.1 `ruleFlows[]` additions

```json
{
  "localVariables": [ { "identity": "a2988:MyCounter", "name": "MyCounter", "variableType": "Number" } ],
  "variableReferences": [ {
    "name": "MyCounter", "scope": "local", "localIdentity": "a2988:MyCounter",
    "operation": "write", "usageRole": null, "evidenceKind": "action", "field": "value"
  } ],
  "nonResolvedVariableReferences": [ {
    "name": "LoadCount", "status": "ambiguous", "operation": "read", "usageRole": null,
    "candidateScopes": ["local", "hub"], "evidenceKind": "condition", "field": "compareTo",
    "reason": "same-name-cross-scope"
  } ]
}
```

- `localVariables[]` - this rule's own declarations, keyed by `identity` (owner-scoped -
  `"<appId>:<name>"` - two rules with their own same-named Local Variable never collide). Decoded
  evidence from the rules this export could read, not a hub-wide inventory the way `hubVariables[]`
  is: a Local Variable belonging to a rule on an undecodable engine, or one this scan could not
  read, is simply absent, not counted as zero.
- `variableReferences[]` - resolved (local or hub scope confirmed) reads/writes only.
  `localIdentity` is non-null exactly when `scope` is `"local"`, joining back to this same rule's
  own `localVariables[]` entry - a Local Variable reference is always satisfied by its own owning
  rule, never another rule's declaration.
- `nonResolvedVariableReferences[]` - a reference this export could not safely resolve, in either
  of two distinct ways `status` distinguishes: `"ambiguous"` (a Local and Hub Variable share the
  exact same name inside this one rule - a genuine Rule Machine storage-format ambiguity, not a
  decoding gap; `candidateScopes` lists which scopes collided) or `"unresolved"` (the name matches
  nothing this export can confirm - possibly renamed, deleted, or a decoder limitation). Neither
  case creates a `hubVariables[]` edge or a Local Variable definition.

### 19.2 What did not change

`hubVariables[]`'s own shape and `identitySource` semantics (section 18.1) are unchanged - a Local
Variable is never listed there under any circumstance, by design. `edges[]`'s `write`/`read` kinds
still only ever target a Hub Variable in this schema; Local Variable edges do not exist until
schema 6 (section 20).

## 20. Schema 6 (v2.1.6) delta

Local Variables become first-class graph nodes and export citizens, not just names inside
`ruleFlows[]`. A Local Variable that is declared but never read or written by its own rule is now
still represented, isolated the same way an orphaned app already was. Owner-scoped identity
(section 19) is what makes this safe: two rules' own same-named Local Variables render as two
distinct nodes, never merged. `graphSchemaVersion` moved 7 -> 8 alongside this change, since the
persisted graph shape itself gained a node kind.

### 20.1 `edges[]` can now target a Local Variable

An edge whose `relationship` is `write` or `read` and whose `toId` is **absent from
`hubVariables[]`** is a Local Variable reference, not a data gap. Resolve it by flattening every
`ruleFlows[].localVariables[]` array (across all rules) and matching `toId` against `identity` -
there is no separate top-level Local Variable array; this flattening is intentional so the export
does not carry the same data twice. Do not treat an unmatched `toId` as an error before checking
there first.

### 20.2 New limitation: an unreferenced Local Variable is not evidence of a problem

A Local Variable with no matching `edges[]` entry has no proven decoded reference in that rule -
not read in a trigger, condition, or action, and not written. The same "may simply be unused"
caveat that already applies to a Hub Variable in `insights.hubVariables.noDecodedUsage` (section
18.4) applies here too, just without a dedicated `insights` finding for it yet.

### 20.3 What did not change

`hubVariables[]` is unaffected - Local Variables are not, and will not be, added to it; the two
remain structurally distinct because their scope (one rule versus hub-wide) is a real platform
difference, not a presentational one. No new root field was added for this change - both new
capabilities (19 and 20) live entirely inside the existing `ruleFlows[]` and `edges[]` arrays.

## 21. Schema 7 (v2.1.7) delta

Device discovery gained a second relationship kind. `graphSchemaVersion` moved 8 -> 9 alongside
this change (a new edge kind, like the schema-6 Local Variable node kind, changes the persisted
graph shape the export is built from).

### 21.1 `edges[]`: new `hasComponent` relationship

| Relationship | Meaning |
| --- | --- |
| `hasComponent` | A device-owned component device (`isComponent: true`, created by a parent *device driver* rather than an app - Shelly, Bond, and Matter bridges are confirmed examples) belongs to its parent device. Structural inventory ownership, like `owns` (section 9), but device-to-device rather than app-to-device - `fromId` is a device, not an app, which no other relationship in section 9's table does. Not evidence either device commands the other. |

Background: `/hub2/devicesList`, the endpoint every `devices[]` record is built from, returns a
hierarchical response - a device-owned component can be represented nested inside its parent
entry's own `children` array rather than as a top-level sibling. Before this schema, such a
component was invisible to discovery entirely if nothing else (a rule, a dashboard, another app)
happened to reference it independently. It is not specific to Matter, or to any one integration -
the distinguishing property is `isComponent: true` on a device-owned child, not "has a parent" in
general; an app-owned child device (for example, several Kasa/Tapo/CoCoHue integrations' own
devices) does not set that flag and was never affected.

### 21.2 What did not change

No new root field. `owns` (section 9) is unchanged in meaning and still never has a device as
`fromId` - only `hasComponent` does. Pivot-table-style consumers of this export should note that
`hasComponent` is the one relationship kind in section 9's table with a device, not an app, as its
source; a consumer that assumed every edge has an app endpoint (true of every other kind in this
schema) must update that assumption for this one.

## 22. Schema 8 (v2.1.7) delta

Disabled state - both the per-device hub toggle and the per-app/rule status already carried in
`apps[].status` - becomes structured, distinct data instead of a decorated label or a collapsed
value. `graphSchemaVersion` moved 9 -> 10 alongside this change (device and app nodes gain new
fields, same reasoning as every prior graph-shape bump in this history).

### 22.1 `devices[]`: new `disabled` field

| Field | Type | Meaning |
| --- | --- | --- |
| `disabled` | boolean | The hub's own per-device Disabled toggle - `true` if the device is turned off entirely, independent of any app or rule state. Never inferred from anything indirect (missing subscriptions, inactivity, orphan status, driver type, or parent-child position) - always the hub's own reported value from `/hub2/devicesList`. |

### 22.2 `apps[].status`: `paused-or-disabled` retired in favour of `disabled` and `paused`

Prior schemas collapsed two independent hub signals into one status value. As of this schema they
are reported separately:

| Old value (schema 7 and earlier) | New value(s) (schema 8+) |
| --- | --- |
| `paused-or-disabled` | `disabled` (the app-level Disabled toggle, any app type) or `paused` (Rule Machine's own paused execution state, only ever true for a rule that has that concept) |

When both are independently true for the same app, `status` reports `disabled` - the more
encompassing of the two. A consumer that matched on the literal string `paused-or-disabled` will no
longer see that value; it must match `disabled` and `paused` instead.

### 22.3 What did not change

No new root field beyond `devices[].disabled`. Every other `apps[]` field, and every field on every
other node kind, is unchanged. The map's own paused/disabled visual treatment (grey fill, unchanged
node shape and icon) is likewise unchanged - only the label text and this export's structured data
gained the distinction.

## 23. Schema 9 (v2.2.5) delta

Automation Map now discovers statically saved Hub Variable references in webCoRE pistons. This is
consumer-reference evidence only. It does not decode webCoRE execution flow and does not claim that
the reference reads or writes the variable. `graphSchemaVersion` moved 10 -> 11 because the cached
graph can now contain the new relationship and per-piston decoder status.

### 23.1 `edges[]`: new `usesVar` relationship

A `usesVar` edge runs from a webCoRE piston app to a Hub Variable that was independently confirmed
against the authoritative Hub Variable inventory:

```json
{
  "fromId": "a...",
  "toId": "v...",
  "relationship": "usesVar",
  "direction": "unknown",
  "stateful": null,
  "usageRole": null,
  "writeSource": null
}
```

The edge is produced only for a statically stored typed webCoRE variable operand (`t: "x"`) whose
name begins `@@`. Plain webCoRE globals (`@`) and ordinary text containing the same characters do
not qualify. A name absent from the authoritative Hub Variable inventory creates no variable node.
Dynamic variable names assembled at runtime cannot be discovered this way.

Schema 9 adds nullable `direction` to every exported edge. Its value is `"unknown"` for `usesVar`
and `null` for every earlier relationship kind, whose established direction semantics are unchanged.

### 23.2 `apps[]`: webCoRE decoder status

Every webCoRE piston has a `hubVariableDecode` object:

```json
{
  "status": "complete",
  "relationship": "usesVar",
  "error": null
}
```

`status` is `complete`, `not-present`, or `error`. `not-present` means the piston had no saved
`chunk:N` configuration and is not itself a scan failure. On `error`, `error` is a fixed decoder
code such as `missing-chunk` or `invalid-json`; raw saved configuration, exception text and variable
values are never exported. Non-webCoRE apps have `hubVariableDecode: null`.

### 23.3 Scan, summary and insights additions

- `scan.webcoreVariableDecodeIssues` lists `{app,error}` records. A non-empty list makes
  `scan.status` `complete-with-gaps`, while all other successfully mapped relationships remain valid.
- `scan.hubVariableRelationships.supportedEngines` now distinguishes Rule Machine read/write
  decoding from webCoRE saved-reference use.
- `summary.webcoreHubVariableUseCount` counts `usesVar` edges.
- `summary.webcoreVariableDecodeIssueCount` counts affected pistons.
- `insights.hubVariables.directionUnknownUsage` contains `{variable,usedBy[]}` records.
- `insights.hubVariables.webcoreDecodeIssues` repeats the structured decoder gaps for consumers that
  work from insights.
- `insights.hubVariables.noDecodedUsage` now means no decoded `read`, `write`, or `usesVar`
  relationship. Absence still does not prove that a variable is unused.

### 23.4 What did not change

`ruleFlows[]` remains the decoded Rule Machine flow collection. webCoRE pistons do not gain a
synthetic flow entry. Hub Variable values remain excluded. Earlier `read` and `write` meanings are
unchanged, and consumers must not convert `usesVar` into either of them.

## 24. Schema 10 (v2.2.6) delta

Source-backed inspection of webCoRE's runtime paths now permits saved Hub Variable references to be
classified as reads and writes. `graphSchemaVersion` moves 11 -> 12 because a cached schema-11 graph
contains only the earlier direction-unknown `usesVar` relationship.

The saved-piston format, `@@` Hub Variable namespace, classification rules, verification fixtures,
and fail-closed boundaries are documented in `Supporting Docs/webcore_hub_variable_decoding.md`.

### 24.1 `edges[]`: webCoRE `read` and `write`

A structurally proven webCoRE read or write uses the existing variable relationship names:

```json
{
  "fromId": "a...",
  "toId": "v...",
  "relationship": "read",
  "direction": null,
  "stateful": null,
  "usageRole": "unknown-read",
  "writeSource": null
}
```

```json
{
  "fromId": "a...",
  "toId": "v...",
  "relationship": "write",
  "direction": null,
  "stateful": null,
  "usageRole": null,
  "writeSource": null
}
```

webCoRE reads use `usageRole: "unknown-read"` because direction is proven without reconstructing a
trigger, constraint, or monitor flow role. `writeSource` remains `null` because webCoRE assignment
decoding does not identify a Rule Machine-style source device attribute.

The `usesVar` relationship remains in the schema as a fail-safe for a recognized, inventory-confirmed
reference whose direction cannot be proven. Consumers must not reinterpret it as a read or write.

### 24.2 `apps[]`: decoder relationship capability

The per-piston decoder object replaces singular `relationship` with the relationships the decoder
can emit:

```json
{
  "status": "complete",
  "relationships": ["read", "write", "usesVar"],
  "error": null
}
```

The `status` and fixed-error semantics introduced in schema 9 are unchanged.

### 24.3 Summary counts

`summary.webcoreHubVariableUseCount` now counts every webCoRE variable edge across `read`, `write`,
and `usesVar`. Schema 10 adds:

- `webcoreHubVariableReadCount`;
- `webcoreHubVariableWriteCount`; and
- `webcoreHubVariableUnknownUseCount`.

The existing scan-quality and decoder-error fields remain unchanged. webCoRE pistons still do not
receive synthetic entries in `ruleFlows[]`.

## 25. Schema 11 (v2.2.7) delta

webCoRE parent device permissions and partial piston subscription snapshots are no longer exported
as operational device relationships. They do not prove which piston reads or controls a device, so
retaining them would give consumers a confidently misleading topology.

Each webCoRE entry in `apps[]` now states the omitted coverage explicitly through
`deviceRelationshipCoverage`:

- `"not-decoded"` for a webCoRE piston; and
- `"parent-permissions-omitted"` for the webCoRE container.

The field is `null` for other app types. webCoRE Hub Variable `read`, `write`, and fail-safe
`usesVar` relationships are unchanged and remain in `edges[]`. No piston-to-device relationship is
inferred from the parent app's permissions or from a piston's current subscriptions.

## 26. Schema 12 (v2.2.8) delta

Two additions, both decoded from the same saved piston configuration schema 9-11 already read:
owner-scoped webCoRE piston local variables, and direct physical-device reads/actions reconciled
against the owning webCoRE parent's own permitted-device list. Neither reconstructs step-by-step
webCoRE flow - `apps[].hasDecodedFlow` remains `false` for every webCoRE piston.

**Local variables.** A new top-level `localVariables[]` array holds every owner-scoped Local
Variable definition across every supported engine - the Rule Machine projection nested in
`ruleFlows[].localVariables` is unchanged and still present, but a webCoRE piston never gets a
`ruleFlows[]` entry at all, so this is the only place its own locals are enumerated. Each entry:

```json
{
  "identity": "a123:Example",
  "name": "Example",
  "ownerAppId": "a123",
  "ownerAppName": "Example piston",
  "engine": "webCoRE",
  "variableType": null,
  "engineVariableType": "dynamic",
  "unreferenced": true
}
```

`variableType` is a friendly normalized display type when one is known, `null` rather than guessed
otherwise. `engineVariableType` preserves webCoRE's own saved type string (`dynamic`, `integer`,
etc.) and is only ever present for a webCoRE-owned entry. `unreferenced` mirrors the graph's own
`unreferencedLocal` flag - declared with no proven decoded read or write anywhere. `summary.
localVariableCount` is now counted directly from this array (every engine), not summed from
`ruleFlows[].localVariables` alone as in schema 11 and earlier.

**Direct device relationships.** `deviceRead` is a new edge relationship: a webCoRE piston has a
direct, statically decoded physical-device attribute read. Its exact trigger/condition/monitor role
is not decoded - only that a read happened, and on which attribute (see `attribute` below).
`direction` is `"unknown"` on a `deviceRead` edge, same as `usesVar`. A direct device action from a
webCoRE piston reuses the existing `action` relationship Rule Machine already produces; `stateful` on
a webCoRE action edge is deliberately `null`, never inferred `false` - the command name is proven,
whether it leaves a lasting state is not, and that is a different thing from Rule Machine's own
confirmed-`false` (a device the app's own `STATEFUL_CAPABILITIES` catalogue proved momentary).

Two new optional evidence fields on `edges[]`: `attribute` (the saved attribute a `deviceRead`
decoded, `null` otherwise) and `commands` (the command names a webCoRE action decoded, `null`
otherwise - task parameter values are never included). Both device relationship kinds are resolved
only against the permitted-device list of the specific webCoRE parent app that piston belongs to -
never a different parent's list, never the whole-hub device inventory - using webCoRE's own device
hash construction (`":" + MD5("core." + deviceId) + ":"`, confirmed against current webCoRE source
and by resolving a live piston's read and action tokens to their real devices).

`apps[].deviceRelationshipCoverage` for a webCoRE piston is now real per-piston coverage rather than
the fixed `"not-decoded"` schema 11 always reported: `"complete"` (every direct device operand
resolved), `"partial"` (at least one resolved, at least one did not - see `edges[]` for what did),
`"none"` (a clean decode found zero direct device operands), or `"error"` (the whole piston decode
failed). The webCoRE container's own value is unchanged - always `"parent-permissions-omitted"`.

**What stays unsupported.** A device reached through a variable-backed list, webCoRE's own
current-triggering-device placeholder, or a location/virtual-device operand does not produce a
`deviceRead` or `action` edge - none of these can be resolved from static saved configuration alone,
and none are guessed at. `scan.webcoreDeviceReconciliationGaps` counts only genuine reconciliation
failures (an unresolved or ambiguous device hash, or a missing parent index) toward
`scan.status: "complete-with-gaps"` - the by-design coverage limits above are expected outcomes, not
gaps, and do not affect scan status.

## 27. webCoRE piston flow (delta)

A webCoRE piston now produces a decoded flow. `apps[].hasDecodedFlow` is `true` for a piston whose
saved configuration decoded into at least one step, and that piston appears in the same `ruleFlows[]`
collection Rule Machine, Notifier and Visual Rule Builder 2.0 already use. Nothing about the
`ruleFlows[]` entry shape changed; what changed is which apps can appear in it.

The earlier statements that webCoRE never gains a flow entry, and that `hasDecodedFlow` is always
`false` for a piston, were accurate for the schema they were written against (sections 23.4 and 26)
and are left as the historical record. This section supersedes them.

**What is decoded.** Statement order and branch structure only, resting on the semantic evidence
already gated for all twelve webCoRE statement types: an `on` statement contributes one trigger step
per saved event matcher; `if` contributes an ordered `if`/`elseif`/`else`/`endif` structure; a switch
contributes its ordered cases as one decision chain; loops contribute a delimited enter and exit
block; an action contributes one step per task, in saved order, carrying that statement's own device
list.

**Condition text.** A condition is transcribed from its own saved spelling, not interpreted: the
subject (a device and its attribute, or a variable, virtual, argument or constant operand exactly as
stored), the saved operator with its underscores removed, and the right-hand operand. It is composed
only when every part can be named in full, which means every device token in it resolved to a real
name. If any part cannot be, the whole condition falls back to the explicitly undecoded step rather
than printing half a sentence. The number of values a comparison takes comes from the `(sP)` field of
webCoRE's own comparison catalogue: every one must print (a two-value comparison reads
`time is between 08:00 and 17:00`), a list or map constant does not print, and a comparison with a
`(sT)` time window (`was`, `stays`, `changed`, `did_not_change` forms) or an operator outside the
catalogue falls back, since the window is not transcribed. Before 2026-09-13 an untranscribable value
was silently dropped, which could render `Lamp's switch is`.

**Nested condition groups.** A group is composed as a bracketed sub-sentence joined by its own saved
operator, so a grouped condition reads as `(mode is Home or mode is Away) and phase is Night` rather
than collapsing the statement it belongs to. Groups nest, bounded at six levels. A group the decoder
can read nothing out of, or one deeper than that bound, stays opaque.

**What is still not decoded, and is visibly marked so.** An opaque part collapses its whole condition
to `condition not decoded` (or `3 conditions not decoded`) rather than printing half a sentence; the
same happens when any device in the condition cannot be named. An unrecognised statement type becomes
a visible `not decoded` block rather than being dropped, so a chart never silently omits part of a
piston. A switch case value is not decoded: each case shows as `case not decoded`, and the default
branch, read from the switch's `e` list as the executor does, shows as `else`. With fall-through
(`ctp` `e`) the chain is an approximation, since execution can continue into later cases.

**Task parameters.** A task transcribes its saved parameters beside its command name, reading as
`setVariable(localCounter, @@AMGateA_NumShared)`. Each parameter is an operand printed exactly as
stored, with no meaning claimed for the command itself, and the list is shown only when every
parameter yields text: a task holding a parameter kind with no transcription, such as a device
selection, keeps its bare command name rather than printing a list with holes in it. webCoRE's own
display templates would give properly worded labels rather than raw command names; they are not
transcribed, so the command appears as saved.

**Device names.** Flow steps carry webCoRE device tokens, not names, until the export is assembled:
a token is only ever resolved against the permitted-device list of the specific webCoRE parent that
piston belongs to, reusing the same hash construction and the same never-guess contract section 26
already describes. A token that does not resolve cleanly is shown as an unresolved device marker
rather than being matched by label.

**Unchanged.** No flow step becomes an edge. Hub Variable, local-variable and direct device
relationships are exactly as section 26 describes. Parent-app permitted-device selections remain
omitted as permissions rather than relationships.

## 28. Schema 13 (v2.3.0) delta: webCoRE device-read roles

A piston's direct physical-device read is no longer always reported as `deviceRead`. Where the read
is reached through an `on` event, or through a condition on an `if`, `while`, `repeat` or else-if
branch, the edge takes the `trigger` or `constraint` relationship instead, the same two kinds Rule
Machine already uses for the same thing. Section 26's statement that a piston device read is always
`deviceRead`, and that its trigger/condition role is never decoded, was accurate for the schema it
was written against and is left as the historical record. This section supersedes it.

`graphSchemaVersion` moves 14 -> 15 alongside this change. The role is decided during the decode pass
and stored with the read, so a cached schema-14 graph holds no roles at all: every read in it would
fall back to `deviceRead`. Without the bump the app would consider that cache current and never
prompt for the rescan that fixes it.

**Why this is not an inference.** webCoRE defines every comparison in one of exactly two blocks,
conditions or triggers (`parent.getChildComparisons`), and its own subscription pass records which
one applied in `ct`. The decoder reads that classification back and treats the two as corroborating
sources rather than ranking them, because neither can arbitrate the other: `subscribeAll` can
legitimately downgrade a trigger comparison to a condition before writing `ct`, and a saved `ct` can
be stale if a condition was edited after the piston was last opened.

The rule is therefore tri-state. When `ct` agrees with the operator's own block membership, or when
`ct` is absent (a paused piston carries none), that role is published. When they conflict, when the
operator is not in either block, or when `ct` is not a value this decoder recognises, no role is
published and the read stays `deviceRead`. No judgement is made about which comparisons feel like
events, and a role that might be false is never published in preference to admitting the gap.

**What stays `deviceRead`.** A read this decoder cannot attribute to either role, such as one inside
an expression or a task parameter. No read is ever reported as `monitor`.

**Field effects.** `attribute` now rides `trigger` and `constraint` edges as well as `deviceRead`,
carrying the same bounded evidence (the saved attribute name, never a value). `direction` is
unchanged: `"unknown"` on `deviceRead` and `usesVar` only, because a role-attributed read has the
same direction convention as any other trigger or constraint edge. A consumer counting piston device
relationships must therefore read all three kinds, not `deviceRead` alone.

## 29. Schema 14 (v2.3.2) delta: dead constraints and migration ratings

Two additions. Both are new fields; nothing existing changed shape.

### 29.1 `edges[].unusedConstraint`

Only meaningful on a `constraint` edge, `null` on every other relationship kind, the same
convention `stateful` already follows.

- `true`: the device is selected in a condition that no action and no Required Expression
  evaluates, so the relationship exists in the rule's configuration but gates nothing. The
  rule will behave as if the condition were not there.
- `false`: the condition is evaluated by at least one action, or by the Required Expression.

Scope matters. The claim is about **this app only**. The same device can be a live trigger
for another rule, so `unusedConstraint: true` is never a statement that the device is unused
on the hub. The underlying determination is the same one the map draws as the `UNUSED` tag
beside a device in a focused view, and it comes from the rule's own stored action list,
`eval` groups and `hasPredicate`, not from inference.

A rule mid-build legitimately holds conditions nothing uses yet, so this is an observation,
not a fault.

### 29.2 `migrationRatings[]`

webCoRE pistons only, one record per piston, generated at export time rather than at scan
time, so each record reflects the piston as it stands when the file is written.

```json
{
  "id": "a3089",
  "name": "Evening lights",
  "status": "complete",
  "ruleMachine": {
    "level": 1,
    "label": "Direct equivalent, simple",
    "reasons": ["Every part has a direct equivalent"],
    "partsNeedingRework": 0,
    "automaticConversion": true
  },
  "visualRuleBuilder": { "level": 4, "label": "A lot of rework", "reasons": ["2 of 3 parts need rework"],
                         "partsNeedingRework": 2, "automaticConversion": false }
}
```

- `level`: 1 (direct equivalent) to 5 (rebuilding is likely easier), or `null` when the
  piston contains parts this app does not recognise yet. `label` is the matching words.
- `reasons`: the short summary lines behind that rating, at most three.
- `partsNeedingRework`: how many decoded parts need manual work.
- `automaticConversion`: whether the proven converters could do it with no hand work. This is
  a narrower question than the rating: a piston can rate well and still not convert
  automatically.
- `status`: `complete` for a piston that has been rated, `not-rated` for one nobody has
  assessed on this hub yet. A `not-rated` record carries `null` ratings; opening the webCoRE
  Migration Assessment panel rates every piston and fills them in.
- `ratedAt`: when that rating was taken, ISO 8601.
- `stale`: `true` when the rating predates the last graph rebuild, so the piston may have
  changed since. The rating is still reported rather than dropped, because usually it has not.

The full per-part breakdown is deliberately not exported. It lives in the Migration Assessment
panel, and including it would dominate the file. A rating describes effort, never whether a
piston should be migrated at all.

**Where these come from:** ratings are computed by the Migration Assessment panel and cached on
the hub, and the export reads that cache in one call. It performs no hub reads of its own, so
export speed is unchanged from earlier schemas. The trade-off is freshness, which is what
`ratedAt` and `stale` are for.

## 30. v2.4.3 additive fields: Rule Machine construct inventory

No `exportSchemaVersion` bump. These fields are additive, which section 2 already allows
within a schema version, and no existing field changes meaning.

### 30.1 `apps[].rmConstructs` and `ruleFlows[].rmConstructs`

| field | type | required | meaning |
| --- | --- | --- | --- |
| `rmConstructs` | string[] | no | Sorted, unique Rule Machine construct tokens observed in the recognized saved setting families for this rule |

Tokens are `action:<actSubType>`, `trigger:<capability>`, `condition:<type>`, `option:<name>` and
`structure:<name>`. They are the same extraction the RM 5.1 coverage report is built on, published
rather than recomputed, and they carry no device, value or message content. `apps[]` is the complete
publication point for every scanned Rule Machine app whose extraction ran. When a decoded flow
exists, its `ruleFlows[]` entry repeats the same array as a consumer convenience. A valid inert or
no-action Rule Machine rule can therefore have `apps[].rmConstructs` while having no `ruleFlows[]`
entry at all.

The inventory remains rule-scoped. Proven action and trigger associations are also published on the
matching `steps[].constructs` entry described below. Condition, option and structure tokens are not
step-associated. These arrays describe observed saved settings, not proof that every stored setting
is reachable in the rule's current live action path. They do not say which value was configured or
whether anything ran. They cannot reconstruct the rule, and never repair, qualify or supersede an
unresolved or ambiguous `steps[].references` record: a consumer must surface that caveat first.

**Absent is not empty.** The field appears only on app entries whose engine extraction ran, which
today means Rule Machine 5.1 and Button Rule 5.1. An absent field means not applicable to that engine. An empty array means
extraction ran and found none. A `ruleFlows[]` copy exists only when the app also has decoded flow
steps. Do not read these states as the same, and do not synthesize an empty array for an engine that
has no extraction.

The extractor recognises a fixed set of Rule Machine setting families. A feature stored under an
unrecognised family is invisible rather than reported as unknown, so the absence of a token is not
proof the rule lacks that feature.

### 30.2 `ruleFlows[].steps[].constructs`

| field | type | required | meaning |
| --- | --- | --- | --- |
| `constructs` | string[] | no | Exact normalized construct token proven for this Rule Machine trigger or action row |

This field is emitted only where the association is direct: a positive saved `tCapab<n>` trigger row
or an `actSubType.<n>` action row. It is not inferred from the rendered label. Conditions are omitted
because no per-step association has yet been proven. Other engines and Rule Machine steps without a
saved subtype omit the field rather than manufacturing one.

### 30.3 `rmConstructVocabularyVersion` (root)

| field | type | required | meaning |
| --- | --- | --- | --- |
| `rmConstructVocabularyVersion` | integer | yes | Version of the token spelling and meaning; `1` as of v2.4.3 |

Versioned separately from `exportSchemaVersion` because token values can change without the JSON
shape changing, and consumers will join on them. Treat an unrecognised token as an opaque,
forward-compatible value. Never infer from a token's absence that a Rule Machine feature is absent
unless the vocabulary version and extraction coverage support that claim.

### 30.4 `rmConstructVocabulary` (root)

| field | type | required | meaning |
| --- | --- | --- | --- |
| `rmConstructVocabulary` | object | yes | Definitions for opaque construct tokens, keyed by the exact token |

Each definition contains `category`, `meaning`, and `haiCapabilityId` where the HAI capability
catalogue has an explicit mapping. The dictionary intentionally omits self-describing condition and
trigger tokens and `option:logging`; absence from the dictionary therefore does not mean a token is
unknown or unsupported. Version 1 defines the 32 opaque `action:getXxx` values observed in the
v2.4.3 assessment corpus, plus `structure:actionDelay`, `structure:conditionalTrigger`, and
`option:displayCurrentValues`.

### 30.5 What did not change

References, local and hub variable handling, edges and insights are untouched. No parameter values,
raw Rule Machine setting keys or runtime evidence are added. Step associations project saved values
already used by the rule-level extraction; they add no label matching or inferred decoding.
