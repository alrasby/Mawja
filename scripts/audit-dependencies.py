#!/usr/bin/env python3
"""Query OSV for exact resolved Maven production modules; unavailable != clean."""
import json,pathlib,time,urllib.request,sys
source=pathlib.Path('app/build/reports/audit/dependencies.tsv')
entries=[dict(zip(('group','name','version'),line.split('\t'))) for line in source.read_text().splitlines() if line]
results=[]
for offset in range(0,len(entries),100):
    batch=entries[offset:offset+100]
    data={'queries':[{'package':{'ecosystem':'Maven','name':e['group']+':'+e['name']},'version':e['version']} for e in batch]}
    for attempt in range(3):
        try:
            request=urllib.request.Request('https://api.osv.dev/v1/querybatch',data=json.dumps(data).encode(),headers={'Content-Type':'application/json'})
            response=json.load(urllib.request.urlopen(request,timeout=30))
            assert len(response['results'])==len(batch)
            results.extend(dict(e,advisories=r.get('vulns',[])) for e,r in zip(batch,response['results']))
            break
        except Exception:
            if attempt==2:raise
            time.sleep(2)
report={'source':'https://api.osv.dev/v1/querybatch','utc':time.strftime('%Y-%m-%dT%H:%M:%SZ',time.gmtime()),'modules':results,'limitations':'No matching advisory does not establish absence of vulnerabilities; JitPack/unknown packages and embedded native code may lack coverage.'}
(source.parent/'osv-report.json').write_text(json.dumps(report,indent=2))
findings=[e for e in results if e['advisories']]
print(json.dumps({'modules':len(results),'modulesWithAdvisories':findings},indent=2))
if findings:sys.exit('Review and resolve matching advisories before release')
