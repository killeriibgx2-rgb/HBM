#!/usr/bin/env python3
"""Evaluate exact Java timing AST from the applied patches. Requires javalang.
This is NOT a mod compilation or a JVM test. No jar is built.
"""
from pathlib import Path
import math
import subprocess
import tempfile
import javalang

repo = Path(__file__).resolve().parents[1]
name = 'src/main/java/com/hbm/util/ExplosionVisualMath.java'
p17 = (repo/'patches/ntm-ce/0017-explosion-horizon-atmosphere.patch').read_text()
section = p17.split('diff --git a/'+name+' b/'+name+'\n', 1)[1].split('\ndiff --git ', 1)[0]
source = '\n'.join(s[1:] for s in section.splitlines() if s.startswith('+') and not s.startswith('+++'))+'\n'
with tempfile.TemporaryDirectory() as directory:
    path = Path(directory)/name
    path.parent.mkdir(parents=True)
    path.write_text(source)
    subprocess.run(['git','apply','--include='+name,str(repo/'patches/ntm-ce/0018-explosion-dust-afterglow.patch')], cwd=directory, check=True)
    tree = javalang.parse.parse(path.read_text()).types[0]
methods = {m.name:m for m in tree.methods}
constants = {d.name:float(d.initializer.value) for f in tree.fields for d in f.declarators}

def ev(node, env):
    if isinstance(node,javalang.tree.Literal):
        out = {'true':True,'false':False}.get(node.value)
        if out is None: out=float(node.value.rstrip('DFdf'))
    elif isinstance(node,javalang.tree.MemberReference): out=env[node.member]
    elif isinstance(node,javalang.tree.TernaryExpression):
        out=ev(node.if_true if ev(node.condition,env) else node.if_false,env)
    elif isinstance(node,javalang.tree.BinaryOperation):
        a,b=ev(node.operandl,env),ev(node.operandr,env)
        out={'+':lambda:a+b,'-':lambda:a-b,'*':lambda:a*b,'/':lambda:a/b,
             '<':lambda:a<b,'==':lambda:a==b,'>=':lambda:a>=b,'||':lambda:bool(a or b)}[node.operator]()
    elif isinstance(node,javalang.tree.MethodInvocation):
        args=[ev(a,env) for a in node.arguments]
        if node.qualifier=='Math': out={'min':min,'max':max,'sqrt':math.sqrt}[node.member](*args)
        else:
            assert node.qualifier in ("", "ExplosionVisualMath", "ExplosionDustMotion")
            out=call(node.member,*args)
    elif isinstance(node,javalang.tree.Cast): out=ev(node.expression,env)
    else: raise ValueError(node)
    for op in getattr(node,'prefix_operators',[]) or []:
        if op=='-': out=-out
        else: raise ValueError(op)
    return out

def call(name,*args):
    method=methods[name]
    env={**constants,**dict(zip([p.name for p in method.parameters],args))}
    for statement in method.body:
        if isinstance(statement,javalang.tree.IfStatement):
            if ev(statement.condition,env): return ev(statement.then_statement.expression,env)
        elif isinstance(statement,javalang.tree.LocalVariableDeclaration):
            for d in statement.declarators: env[d.name]=ev(d.initializer,env)
        elif isinstance(statement,javalang.tree.ReturnStatement): return ev(statement.expression,env)
        else: raise ValueError(statement)

checks=0
def check(value):
    global checks
    checks+=1
    assert value, f'check {checks}'

check(not call('isAirBurst',129.999,100))
check(call('isAirBurst',130,100))
for air,duration in [(False,1200),(True,3600)]:
    check(call('dustTicks',air)==duration)
    for distance in [0,250,1000,30000000]:
        arrival=call('arrival',distance)
        check(call('dust',arrival-1,distance,64,150,air)==0)
        check(call('dust',arrival+60,distance,64,150,air)==1)
        check(call('dust',arrival+duration,distance,64,150,air)==0)
        check(call('orange',arrival+duration,distance,64,150,air)==1)
        check(call('orange',arrival+duration+2400,distance,64,150,air)==0)
    for age in range(-100,10001,3):
        dust=call('dust',age,250,64,150,air)
        orange=call('orange',age,250,64,150,air)
        check(0<=dust<=1 and 0<=orange<=1)
        check(call('dust',age,250,159,150,air)==0)
        check(call('orange',age,250,159,150,air)==0)
check(call('heat',0,0,800)==1)
check(call('heat',640,0,800)==1)
check(call('heat',800,0,800)==0)
check(call('heat',100,100,800)==1)
check(call('heat',100,150,800)==.5)
check(call('heat',100,200,800)==0)
print(f'PASS: {checks} assertions on patched Java AST (not JVM compilation)')
