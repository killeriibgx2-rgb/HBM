#!/usr/bin/env python3
"""Validate the pure motion formulas in patch 0019 using the existing Java AST evaluator.
Requires javalang. Not a JVM compilation, graphics test or performance benchmark.
"""
from pathlib import Path
import math
import runpy
import javalang

repo=Path(__file__).resolve().parents[1]
base=runpy.run_path(str(repo/'tools/test-explosion-atmosphere.py'))
name='src/main/java/com/hbm/util/ExplosionDustMotion.java'
patch=(repo/'patches/ntm-ce/0019-source-emitted-dust.patch').read_text()
section=patch.split('diff --git a/'+name+' b/'+name+'\n',1)[1].split('\ndiff --git ',1)[0]
source='\n'.join(s[1:] for s in section.splitlines() if s.startswith('+') and not s.startswith('+++'))+'\n'
tree=javalang.parse.parse(source).types[0]
base['methods'].update({m.name:m for m in tree.methods})
call=base['call']
checks=0
def check(v):
    global checks
    checks+=1
    assert v, f'check {checks}'

for i in range(1001):
    sample=i/1000
    size=call('halfSize',sample)
    speed=call('speed',sample)
    check(2.5<=size<=5.5)
    check(.04<=speed<=2.5)
    # Puff size has no radius/age input. Distance changes without billboard inflation.
    check(call('radius',800,speed)>call('radius',400,speed))
    check(call('radius',-1,speed)==0)
    check(math.isclose(call('radius',800,speed),2*call('radius',400,speed)))
for life in [400,1200,3600]:
    for age in range(-1,life+2):
        check(0<=call('opacity',age,life)<=1)
    check(call('opacity',life,life)==0)
    check(call('opacity',0,life)==0)
# All emissions expire with the event's dust stage, not birth+an extra full dust lifetime.
for born in range(800):
    check(call('opacity',3600-born,3600-born)==0)
render=(patch.split('diff --git a/src/main/java/com/hbm/render/world/RenderExplosionDust.java',1)[1]
        .split('\ndiff --git ',1)[0])
added='\n'.join(l[1:] for l in render.splitlines() if l.startswith('+') and not l.startswith('+++'))
check('getHeight(' not in added and 'BlockPos' not in added)
check('beginParticlePositionTexColorLmap(GL11.GL_QUADS,512*4)' in added)
check('life-born' in added)
print(f'PASS: {checks} puff motion/lifetime/structural assertions (AST, not JVM)')
