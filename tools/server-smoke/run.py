"""Prepare fresh test instances. Never touches the installation's world or mods."""
from pathlib import Path
import argparse, os, shutil, subprocess, zipfile

here = Path(__file__).resolve().parent
root = here.parents[1]
parser = argparse.ArgumentParser()
parser.add_argument('name')
parser.add_argument('--source', type=Path, required=True,
                    help='Prepared Windows NeoForge server with win_args.txt and libraries/')
parser.add_argument('--port', type=int, default=25773)
parser.add_argument('--fix', type=Path)
parser.add_argument('--config-test', action='store_true')
parser.add_argument('--pack', action='store_true')
args = parser.parse_args()
base = root/'build/verification'
out = (base/args.name).resolve()
if out.parent != base or out.exists():
    raise ValueError('Choose a fresh test directory name')
src = args.source.resolve()
if not ((src/'win_args.txt').is_file() and (src/'libraries').is_dir() and (src/'eula.txt').is_file()):
    parser.error('--source must contain win_args.txt, libraries/ and eula.txt')
if 'eula=true' not in (src/'eula.txt').read_text().splitlines():
    raise ValueError('Use a server installation with an accepted EULA')
out.mkdir(parents=True)
for name in ('eula.txt', 'win_args.txt'):
    shutil.copy2(src/name, out)
shutil.copytree(src/'libraries', out/'libraries')
props = dict()
if args.pack:
    for name in ('mods','kubejs','config','template','ldlib2'):
        shutil.copytree(src/name, out/name)
    for line in (src/'server.properties').read_text().splitlines():
        if '=' in line and not line.startswith('#'):
            key,val = line.split('=', 1)
            props[key] = val
else:
    (out/'mods').mkdir()
    props.update({'level-type':'minecraft:flat', 'generate-structures':'false','spawn-monsters':'false'})
props.update({'server-ip':'127.0.0.1', 'server-port':args.port, 'view-distance':3,
              'simulation-distance':3, 'online-mode':'false', 'enforce-secure-profile':'false',
              'enable-query':'false', 'enable-rcon':'false', 'level-name':'world'})
(out/'server.properties').write_text(''.join(f'{k}={v}\n' for k,v in props.items()))
java = Path(os.environ['JAVA_HOME'])/'bin'
if args.fix:
    shutil.copy2(args.fix, out/'mods')
if args.config_test:
    classes = out/'classes'
    classes.mkdir()
    raw = next((root/'build/neoForm').glob('*/raw.jar'))
    cp = os.pathsep.join(map(str,[raw,*sorted((out/'libraries').rglob('*.jar'))]))
    subprocess.run([java/'javac.exe','-proc:none','-cp',cp,'-d',classes,here/'Reconfigure.java'],check=True)
    with zipfile.ZipFile(out/'mods/acf_reconfiguration_test.jar','w') as z:
        z.writestr('META-INF/neoforge.mods.toml', '''modLoader="javafml"
loaderVersion="[1,)"
license="MIT"
[[mods]]
modId="acf_reconfiguration_test"
version="1.0"
displayName="Local reconfiguration test"
''')
        for p in classes.rglob('*.class'):
            z.write(p,p.relative_to(classes))
with (out/'console.log').open('wb') as log:
    proc = subprocess.Popen([java/'java.exe', '-Xms256M', '-Xmx3G' if args.pack else '-Xmx1152M',
        '-XX:ActiveProcessorCount=3','-Dhttp.proxyHost=127.0.0.1','-Dhttp.proxyPort=1',
        '-Dhttps.proxyHost=127.0.0.1','-Dhttps.proxyPort=1','@win_args.txt','--nogui'],
        cwd=out,stdin=subprocess.PIPE,stdout=log,stderr=subprocess.STDOUT)
    (out/'pid').write_text(str(proc.pid))
    for _ in range(3600):
        try:
            proc.wait(timeout=1)
            break
        except subprocess.TimeoutExpired:
            if (out/'stop').is_file():
                break
    if proc.poll() is None:
        proc.communicate(b'stop\n', timeout=120)
    raise SystemExit(proc.returncode)
