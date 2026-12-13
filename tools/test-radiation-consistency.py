#!/usr/bin/env python3
"""0022 regression checks on patched Java AST/structure; not a mod build.
Usage: PYTHONPATH=<javalang directory> python tools/test-radiation-consistency.py /path/to/patched/CE
"""
import math
import sys
from pathlib import Path
import javalang

root = Path(sys.argv[1]) / 'src/main/java/com/hbm'
read = lambda name: (root / name).read_text()
field = read('handler/radiation/FieldManager.java')
contam = read('radiation/field/ContaminationField.java')
hazard = read('hazard/HazardSystem.java')
util = read('util/ContaminationUtil.java')
checks = 0

def check(ok):
    global checks
    checks += 1
    assert ok, f'check {checks}'

# Parse every changed file supported by javalang (three others contain baseline
# Java pattern matching/records/switch expressions, unsupported by this parser).
for name in ['handler/radiation/FieldManager.java', 'radiation/field/ContaminationField.java',
             'hazard/HazardRegistry.java', 'hazard/transformer/HazardTransformerRadiationContainer.java',
             'inventory/OreDictManager.java']:
    javalang.parse.parse(read(name))
    check(True)

# Parse changed methods inside files whose unrelated baseline syntax is newer
# than javalang's grammar. Braces inside these methods contain no string braces.
def method_source(source, signature):
    start = source.index(signature)
    opening = source.index('{', start)
    depth = 1
    end = opening + 1
    while depth:
        depth += (source[end] == '{') - (source[end] == '}')
        end += 1
    return source[start:end]

for source, signature in [
    (hazard, 'public static double getRawRadsFromBlock(Block b)'),
    (hazard, 'public static double getRawRadsFromBlock(net.minecraft.block.state.IBlockState state)'),
    (hazard, 'void applyActiveHazards()'),
    (util, 'public static boolean neutronActivateInventory('),
    (util, 'public static boolean neutronActivateItem('),
]:
    javalang.parse.parse('class Regression { ' + method_source(source, signature) + ' }')
    check(True)
javalang.parse.parse('class Regression { void dose() { double offset = entity instanceof EntityPlayer ? 0D : ChunkRadiationManager.proxy.getRadiation(world, pos); } }')
check(True)

# Evaluate the actual level/decay formulas from Java AST, not a copied formula.
tree = javalang.parse.parse(contam).types[0]
methods = {m.name: m for m in tree.methods}
constants = {'LEVEL_EXPOSURE_1': 500., 'ACT_HALFLIFE': 1800., 'LEVEL_RATE_1': .25}

def ev(n, env):
    if isinstance(n, javalang.tree.Literal):
        text = n.value.rstrip('DdFfLl')
        v = float(text)
    elif isinstance(n, javalang.tree.MemberReference):
        v = env[n.member]
    elif isinstance(n, javalang.tree.BinaryOperation):
        a, b = ev(n.operandl, env), ev(n.operandr, env)
        v = {'+': lambda: a+b, '-': lambda: a-b, '*': lambda: a*b,
             '/': lambda: a/b, '<': lambda: a<b, '<=': lambda: a<=b,
             '==': lambda: a==b, '<<': lambda: int(a) << int(b)}[n.operator]()
    elif isinstance(n, javalang.tree.TernaryExpression):
        v = ev(n.if_true if ev(n.condition, env) else n.if_false, env)
    elif isinstance(n, javalang.tree.MethodInvocation):
        args = [ev(a, env) for a in n.arguments]
        assert n.qualifier == 'Math'
        v = {'min': min, 'max': max, 'log': math.log, 'pow': pow}[n.member](*args)
    elif isinstance(n, javalang.tree.Cast):
        v = ev(n.expression, env)
        if n.type.name == 'int': v = int(v)
    else:
        raise AssertionError(n)
    for op in getattr(n, 'prefix_operators', []) or []:
        assert op == '-'
        v = -v
    return v

def call(name, *args):
    m = methods[name]
    env = dict(constants, **dict(zip((p.name for p in m.parameters), args)))
    for s in m.body:
        if isinstance(s, javalang.tree.IfStatement):
            if ev(s.condition, env): return ev(s.then_statement.statements[0].expression, env)
        elif isinstance(s, javalang.tree.LocalVariableDeclaration):
            for d in s.declarators: env[d.name] = ev(d.initializer, env)
        elif isinstance(s, javalang.tree.ReturnStatement):
            return ev(s.expression, env)
        else: raise AssertionError(s)

check(call('levelFor', 0) == 0)
for level in range(1, 9):
    exposure = call('exposureForLevel', level)
    check(call('levelFor', exposure) == level)
    for _ in range(100):
        exposure = call('exposureForLevel', call('levelFor', exposure))
        check(call('levelFor', exposure) == level)
check(call('actDecay', 0) == 1)
check(abs(call('actDecay', 1800) - .5) < 1e-12)
for ticks in range(0, 72001, 40):
    elapsed = ticks/20
    check(abs(call('actDecay', elapsed) - call('actDecay', elapsed/2)**2) < 1e-12)

# Routing/ownership guards: field owns player dose and carrier activation once.
check('entity instanceof EntityPlayer ? 0D :' in read('handler/EntityEffectHandler.java'))
active = hazard.split('void applyActiveHazards()', 1)[1].split('private record', 1)[0]
check('ContaminationUtil.contaminate(' not in active)
check('ContaminationUtil.neutronActivateInventory(' not in active)
check('getRawRadsFromStack(stack) * stack.getCount()' in field)
check('+ ContaminationUtil.getNeutronRads(stack)' in field)
check('getTotalRadsFromStack(stack)' not in field)
for guard in ['seenItems.add(item)', 'seenContainers.add(p)', 'seenContamination',
              'exposed.add(surface)', 'activated.add(pos.toImmutable())']:
    check(guard in field)
check('seen.add(pos)' in contam)
check('state.getBlock()' in field and 'blockCache.get(state)' in field)
check('block.getMetaFromState(state)' in hazard)
check('block.damageDropped(state)' in hazard)
check('neutrons = spec.fast + spec.slow' in field)
check('activationSpectrum.fast + activationSpectrum.slow' in field)
check('neutronActivateInventory(p, spec.total()' not in field)
activation = util.split('public static boolean neutronActivateInventory', 1)[1].split('public static boolean neutronActivateItem', 1)[0]
check('currentItem' not in activation)
check('offHandInventory' in activation and 'armorInventory' in activation)
check('stack.getCount() != 1' not in util)
check('prevActivation * decay + rad' in util)
check('lastDecayTick = nbt.hasKey' in contam)
check('compound.setLong("lastDecayTick"' in contam)
check('activity.get(key) * actDecay(dtSeconds)' not in contam)
check('data.advanceDecay(world.getTotalWorldTime())' in contam)
check('decayOnly(' not in field)
registry = read('hazard/HazardRegistry.java')
check('register(sand_uranium, makeData(RADIATION, u * powder / 8F))' in registry)
check('register(glass_uranium, makeData(RADIATION, u * powder / 8F))' in registry)
check('for(String ore : U.all(MaterialShapes.ORE)) HazardSystem.blacklist(ore);' in registry)
check('if(!isCrate && !isBox) return;' not in read('hazard/transformer/HazardTransformerRadiationContainer.java'))
ore = read('inventory/OreDictManager.java')
check('if (HazardSystem.oreMap.containsKey(key)) continue;' in ore)
check('entry.clone(DictFrame.generatedHazardMultiplier(shape))' in ore)
check('shape == FRAGMENT' in ore and 'shape == DUST' in ore)
print(f'PASS: {checks} radiation AST/formula/structural assertions (not JVM/game tests)')
