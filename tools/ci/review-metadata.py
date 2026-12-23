#!/usr/bin/env python3
"""Mojang republishes a release's version JSON now and then (a refreshed asset index), which breaks the pin in
eaglercraft.properties. This does the review the pin asks for: the new JSON must name the same client jar, Java version and
libraries, every one by its checksum, as the copy reviewed on 2026-12-21. Only then is the pin moved, for this run."""
import hashlib, json, re, sys, urllib.request

REVIEWED = '0dc8579873650215af58c8b7d89cb33c58389b0db5fc147c94a4c295cd24823b'
MANIFEST = 'https://piston-meta.mojang.com/mc/game/version_manifest_v2.json'


def get(url):
    with urllib.request.urlopen(url, timeout=60) as answer:
        return answer.read()


text = open('eaglercraft.properties', encoding='utf-8').read()
version = re.search(r'^minecraft\.version=(.+)$', text, re.M)[1]
entry = next(v for v in json.loads(get(MANIFEST))['versions'] if v['id'] == version)
raw = get(entry['url'])
sha = hashlib.sha1(raw).hexdigest()
if sha != entry['sha1']:
    sys.exit('the version JSON is not what the manifest says')
data = json.loads(raw)
libraries = sorted((l['downloads']['artifact']['path'], l['downloads']['artifact']['sha1'])
                   for l in data['libraries'] if 'artifact' in l.get('downloads', {}))
found = hashlib.sha256(json.dumps(
    [data['downloads']['client']['sha1'], data['javaVersion']['majorVersion'], libraries]).encode()).hexdigest()
print(f"{version}: JSON {sha}, {len(libraries)} libraries, asset index {data['assetIndex']['sha1']}")
if found != REVIEWED:
    sys.exit('the client jar or a library changed: this needs a person to look at it')
print('client jar and libraries as reviewed')
open('eaglercraft.properties', 'w', encoding='utf-8').write(
    re.sub(r'^minecraft\.versionJson\.sha1=.*$', f'minecraft.versionJson.sha1={sha}', text, flags=re.M))
