#!/usr/bin/env bash
set -o pipefail
log="$RUNNER_TEMP/android-test.log"
if ! ./gradlew connectedDebugAndroidTest --no-daemon > "$log" 2>&1; then
    python3 - <<'PY'
import glob, os, xml.etree.ElementTree as ET
failures=[]
for path in glob.glob('app/build/outputs/androidTest-results/connected/**/*.xml', recursive=True):
    for test in ET.parse(path).iter('testcase'):
        for failure in list(test.findall('failure')) + list(test.findall('error')):
            failures.append(test.attrib.get('name', '') + ': ' + (failure.text or failure.attrib.get('message','')))
text='\n'.join(failures) or ''.join(open(os.path.join(os.environ['RUNNER_TEMP'], 'android-test.log')).readlines()[-100:])
print('::error::' + text[-30000:].replace('%','%25').replace('\r','%0D').replace('\n','%0A'))
PY
    exit 1
fi
