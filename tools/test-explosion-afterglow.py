#!/usr/bin/env python3
"""Checks exact afterglow Java formulas via AST. javalang required; no JVM/mod compilation."""
from pathlib import Path
import runpy
import javalang
repo=Path(__file__).resolve().parents[1]
base=runpy.run_path(str(repo/'tools/test-explosion-atmosphere.py'))
patch=(repo/'patches/ntm-ce/0021-explosion-families-twilight.patch').read_text()
name='src/main/java/com/hbm/util/ExplosionAfterglow.java'
section=patch.split('diff --git a/'+name+' b/'+name+'\n',1)[1].split('\ndiff --git ',1)[0]
source='\n'.join(s[1:] for s in section.splitlines() if s.startswith('+') and not s.startswith('+++'))+'\n'
base['methods'].update({m.name:m for m in javalang.parse.parse(source).types[0].methods})
call=base['call']
checks=0
def check(b):
    global checks
    checks+=1
    assert b, f'check {checks}'
red=[call(c,0) for c in ['red','green','blue']]
green=[call(c,1) for c in ['red','green','blue']]
check(red[0]>red[1]*10 and red[0]>red[2]*10)
check(green[1]>green[0]*4 and green[1]>green[2]*10)
check(red==[call(c,99) for c in ['red','green','blue']])
for ambient_step in range(101):
    ambient=ambient_step/100
    check(call('sun',ambient,0)==ambient)
    check(call('sun',ambient,1)==.12)
    check(call('sun',ambient,-1)==ambient)
    check(call('sun',ambient,2)==.12)
    for step in range(101):
        value=call('sun',ambient,step/100)
        check(min(ambient,.12)-1e-9<=value<=max(ambient,.12)+1e-9)
check(call('sun',1,1)<.2)
check(call('sun',0,1)>0)
# Critical event-routing checks in the shipped patch (not runtime networking tests).
check('maxAge, 45F * (float) getScale(), getType()' in patch)
check('event.setInteger("type", type == 1 ? 1 : 0)' in patch)
check('data != null && data.getBoolean("balefire") ? 1 : 0' in patch)
check('torex.physicsAtmosphereEnabled = atmosphere' in patch)
check('EntityNukeTorex.statFacNonNuclear' in patch)
print(f'PASS: {checks} afterglow color/twilight/routing assertions (AST/structure, not JVM)')
