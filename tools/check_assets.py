# Fails if a model, texture or sound that is referred to does not exist
import json,glob,os,sys
A='src/main/resources/assets/scpfacility/'; bad=[]
def ref(kind,r,ext,src):
    if r.startswith('scpfacility:') and not os.path.exists(A+kind+'/'+r.split(':')[1]+ext): bad.append((src,r))
for f in glob.glob(A+'models/**/*.json',recursive=True):
    m=json.load(open(f))
    if 'parent' in m: ref('models',m['parent'],'.json',f)
    for t in m.get('textures',{}).values(): ref('textures',t,'.png',f)
for f in glob.glob(A+'blockstates/*.json'):
    for v in json.load(open(f))['variants'].values(): ref('models',v['model'],'.json',f)
for k,v in json.load(open(A+'sounds.json')).items():
    for s in v['sounds']: ref('sounds',s,'.ogg','sounds.json')
for b in bad: print('missing',b)
print('assets checked,',len(bad),'problems'); sys.exit(1 if bad else 0)
