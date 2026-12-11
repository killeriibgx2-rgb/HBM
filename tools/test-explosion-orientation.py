#!/usr/bin/env python3
"""Structural/geometry checks of patch 0020. Requires javalang; not a graphics/JVM test."""
from pathlib import Path
import subprocess
import tempfile
import javalang
repo=Path(__file__).resolve().parents[1]
patches=sorted((repo/'patches/ntm-ce').glob('*.patch'))

def applied(name,intro):
    patch=patches[intro-1].read_text()
    section=patch.split('diff --git a/'+name+' b/'+name+'\n',1)[1].split('\ndiff --git ',1)[0]
    source='\n'.join(s[1:] for s in section.splitlines() if s.startswith('+') and not s.startswith('+++'))+'\n'
    with tempfile.TemporaryDirectory() as directory:
        path=Path(directory)/name
        path.parent.mkdir(parents=True)
        path.write_text(source)
        for patch in patches[intro:]:
            subprocess.run(['git','apply','--include='+name,str(patch)],cwd=directory,check=True)
        return path.read_text()

dust=applied('src/main/java/com/hbm/render/world/RenderExplosionDust.java',18)
sky=applied('src/main/java/com/hbm/render/world/RenderExplosionVeil.java',17)
tree=javalang.parse.parse(dust)
javalang.parse.parse(sky)
puff=next(m for m in tree.types[0].methods if m.name=='puff')
calls=[s.expression for s in puff.body if isinstance(s,javalang.tree.StatementExpression)
       and isinstance(s.expression,javalang.tree.MethodInvocation) and s.expression.member=='quad']
assert len(calls)==3
assert 'ActiveRenderInfo' not in dust
assert '512*12' in dust
assert 'float shade=air ? .09F : .24F;' in dust
assert 'beginPositionColorQuads(1)' in sky
assert 'disableDepth()' in sky and 'disableAlpha()' in sky
assert sky.count('pushMatrix()')==sky.count('popMatrix()')==2
assert 'float s = 90' not in sky

def value(node,env):
    if isinstance(node,javalang.tree.MemberReference): return env[node.member]
    if isinstance(node,javalang.tree.BinaryOperation):
        a,b=value(node.operandl,env),value(node.operandr,env)
        return a+b if node.operator=='+' else a-b
    raise AssertionError(node)

for size in [2.5,4,5.5]:
    env={'px':17,'py':140,'pz':-100,'size':size}
    for call in calls:
        v=[value(n,env) for n in call.arguments[1:13]]
        points=[v[i:i+3] for i in range(0,12,3)]
        # Every fixed plane is centered exactly at the clump position, not an eye-relative rotation.
        for axis,key in enumerate(['px','py','pz']):
            assert sum(p[axis] for p in points)/4==env[key]
        constant=[axis for axis in range(3) if len({p[axis] for p in points})==1]
        assert len(constant)==1
        for axis in set(range(3))-set(constant):
            assert max(p[axis] for p in points)-min(p[axis] for p in points)==2*size
print('PASS: applied-source parsing, three fixed-axis planes, centered geometry, sky state/clip structure')
