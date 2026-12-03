// Which HAI feed file each build of this app reads, for every mix of HAI builds on a hub, and what the settings
// page says when the file is missing (2.4.56). Runs the app's own functions, sliced by tests/support/AppSource.
//
// The case that prompted it (Gordon, 3 Dec 2026): a production map on a hub whose rules all live on Dev HAI, with
// production HAI removed. The production build read only production's file, found none, reported
// "HAI rules are missing: status code: 404" and drew every HAI rule as a bare app. A hub running production HAI,
// which is every user installing from HPM, must read exactly what it read before.
int passed = 0  // a failed assert stops the run with exit 1, so reaching the end means none failed
String source = new File('apps/automation_map.groovy').getText('UTF-8')
def AppSource = new GroovyClassLoader(this.class.classLoader).parseClass(new File('tests/support/AppSource.groovy'))
String fns = AppSource.functions(source, ['haiFeedNames', 'haiInstalledChannels', 'haiParentInstalled',
                                          'haiFeedErrorWords', 'haiCoverageSummary'])
String fields = ['HAI_PARENT_TYPE_PREFIXES', 'HAI_STATE_FILE', 'HAI_CAPABILITIES_FILE'].collect { AppSource.field(source, it) }.join('\n')
Map state = [:]
def script = new GroovyShell(new Binding([state: state])).parse('import groovy.transform.Field\n' + fields + '\n' + fns + '\n')

String channel = 'production'
Map apps = [:]
script.metaClass.isDevBuild = { -> channel == 'dev' }
script.metaClass.appInfoData = { -> apps }

// The app types each HAI build installs under, as the hub reports them.
Map PROD = [type: 'HAI Engine']
Map DEV = [type: 'HAI Engine (DEV)']
Map PREVIEW = [type: 'HAI Engine (Preview)']
Map RULE = [type: 'HAI Rule Container']
Map OTHER = [type: 'Rule-5.1']
def hub = { List<Map> list -> apps.clear(); list.eachWithIndex { Map a, int i -> apps["${i + 1}".toString()] = a } }
def names = { String b -> channel = b; script.haiFeedNames('hai-am-state.json') }

hub([PROD, OTHER])
assert names('production') == ['hai-am-state.json'] : 'production map with production HAI must read only the plain file'
passed++; println 'ok   production map, production HAI: the plain file only, as before'

hub([PROD, DEV, OTHER])
assert names('production') == ['hai-am-state.json'] : 'production map with both HAI builds must keep reading the plain file'
passed++; println 'ok   production map, production and Dev HAI: the plain file only, as before'

hub([DEV, OTHER])
assert names('production') == ['hai-am-state-dev.json'] : 'production map with only Dev HAI must read Dev HAI\'s file'
passed++; println 'ok   production map, Dev HAI only: Dev HAI\'s file (the 3 Dec 2026 case)'

hub([PREVIEW, DEV])
assert names('production') == ['hai-am-state.json'] : 'a preview HAI writes the plain names, so it counts as the plain build'
passed++; println 'ok   production map, preview and Dev HAI: the plain file'

hub([OTHER, RULE])
assert names('production') == ['hai-am-state.json'] : 'a rule container alone is not a HAI build'
passed++; println 'ok   production map, no HAI: the plain file (fetchHaiFeed reports HAI as not installed)'

// The Dev build keeps its 2.4.54 behaviour.
hub([DEV, PROD])
assert names('dev') == ['hai-am-state-dev.json']
hub([DEV])
assert names('dev') == ['hai-am-state-dev.json']
hub([PROD])
assert names('dev') == ['hai-am-state-dev.json', 'hai-am-state.json']
passed++; println 'ok   Dev map: unchanged from 2.4.54 for every mix'

// The capability file follows the same rule, so it pairs with the state file just read.
hub([DEV])
channel = 'production'
assert script.haiFeedNames('hai-am-capabilities.json') == ['hai-am-capabilities-dev.json']
passed++; println 'ok   the capability file follows the state file\'s channel'

assert script.haiInstalledChannels() == [dev: true, plain: false]
hub([PROD, DEV])
assert script.haiInstalledChannels() == [dev: true, plain: true]
hub([OTHER])
assert script.haiInstalledChannels() == [dev: false, plain: false]
hub([[type: 'HAI Runtime'], [type: 'HAI Runtime (Dev)']])
assert script.haiInstalledChannels() == [dev: true, plain: true] : 'the pre-2026-09-27 parent type still counts'
passed++; println 'ok   installed builds are told apart by app type, the old HAI Runtime type included'

// What the settings page says.
hub([DEV])
state.haiFeed = [state: 'FAILED', error: 'status code: 404, reason phrase: Not Found']
String line = script.haiCoverageSummary([:])
assert !line.contains('status code') : "the hub's 404 wording reached the page: ${line}"
assert line.contains('HAI has not published its rule file yet') && line.contains('scan again shortly')
passed++; println 'ok   a missing feed file is reported in plain words'

state.haiFeed = [state: 'FAILED', error: 'the feed did not answer in time']
assert script.haiCoverageSummary([:]).contains('the feed did not answer in time')
state.haiFeed = [state: 'FAILED', error: 'the feed is on contract hai.am/2, this version reads hai.am/1']
assert script.haiCoverageSummary([:]).contains('hai.am/2')
passed++; println 'ok   every other failure is shown as it was given'

state.haiFeed = [state: 'OK']
assert script.haiCoverageSummary([:]) == ''
hub([OTHER])
state.haiFeed = [state: 'OFF']
assert script.haiCoverageSummary([:]).contains('HAI Engine is not installed')
passed++; println 'ok   a working feed says nothing; no HAI gives the blue not-installed line'

println "${passed} passed"
