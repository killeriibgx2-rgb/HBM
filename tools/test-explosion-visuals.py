#!/usr/bin/env python3
"""Compile/run the exact pure Java visual math shipped in patch 0017. No jar build."""
from pathlib import Path
import subprocess
import tempfile

patch = (Path(__file__).resolve().parents[1] / 'patches/ntm-ce/0017-explosion-horizon-atmosphere.patch').read_text()
name = 'src/main/java/com/hbm/util/ExplosionVisualMath.java'
section = patch.split('diff --git a/' + name + ' b/' + name + '\n', 1)[1]
section = section.split('\ndiff --git ', 1)[0]
source = '\n'.join(line[1:] for line in section.splitlines() if line.startswith('+') and not line.startswith('+++')) + '\n'
harness = '''
import com.hbm.util.ExplosionVisualMath;
public class VisualTest {
    static int checks;
    static void check(boolean b) { checks++; if (!b) throw new AssertionError("check " + checks); }
    public static void main(String[] args) {
        check(!ExplosionVisualMath.isAirBurst(129.999,100));
        check(ExplosionVisualMath.isAirBurst(130,100));
        check(ExplosionVisualMath.coverage(19,0,64,130)==0);
        check(ExplosionVisualMath.coverage(60,0,64,130)==1);
        check(ExplosionVisualMath.coverage(119,250,64,130)==0);
        check(ExplosionVisualMath.coverage(160,250,64,130)==1);
        check(ExplosionVisualMath.coverage(2400,0,64,130)==1);
        check(ExplosionVisualMath.coverage(3000,0,64,130)==0.5F);
        check(ExplosionVisualMath.coverage(3600,0,64,130)==0);
        check(ExplosionVisualMath.coverage(1000,0,142,130)==0);
        check(ExplosionVisualMath.coverage(1000,0,136,130)==0.5F);
        check(ExplosionVisualMath.coverage(3300,30000000,64,130)>0);
        for (int t=-100;t<=4000;t++) {
            float f=ExplosionVisualMath.coverage(t,1000,70,130);
            check(f>=0 && f<=1 && Float.isFinite(f));
        }
        System.out.println("PASS: " + checks + " visual timing/coverage assertions");
    }
}
'''
with tempfile.TemporaryDirectory() as directory:
    root = Path(directory)
    (root / 'ExplosionVisualMath.java').write_text(source)
    (root / 'VisualTest.java').write_text(harness)
    subprocess.run(['javac', '-d', directory, str(root/'ExplosionVisualMath.java'), str(root/'VisualTest.java')], check=True)
    subprocess.run(['java', '-cp', directory, 'VisualTest'], check=True)
