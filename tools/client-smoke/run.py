"""Local NeoForge client test with a synthetic service, always against loopback."""
import argparse
import hashlib
import json
import os
from pathlib import Path
import shutil
import subprocess
import zipfile

here = Path(__file__).resolve().parent
project = here.parents[1]
lab = project / 'build/verification/client'
java = Path(os.environ['JAVA_HOME']) / 'bin'
parser = argparse.ArgumentParser()
parser.add_argument('name')
parser.add_argument('--source', type=Path, required=True,
                    help='Installed Windows NeoForge version directory with matching JSON and JAR')
parser.add_argument('--pack', action='store_true')
parser.add_argument('--extended', action='store_true')
parser.add_argument('--lifecycle', action='store_true')
parser.add_argument('--allow-replay', action='store_true')
parser.add_argument('--fix', type=Path)
parser.add_argument('--port', type=int, default=25773)
parser.add_argument('--version', default='21.1.268')
args = parser.parse_args()
src = args.source.resolve()
if not all((src / (src.name + ext)).is_file() for ext in ('.json', '.jar')):
    parser.error('--source must contain <version>.json and <version>.jar named after the directory')
root = src.parents[1]
libs = root / 'libraries'
if not (libs / 'net/neoforged/neoforge' / args.version).is_dir():
    parser.error('Missing NeoForge libraries for ' + args.version)
out = (lab / args.name).resolve()
if out.parent != lab:
    raise ValueError("Test output must be a direct child of the lab directory")
out.mkdir(parents=True)
game = out / 'game'
manifest = json.loads((src / (src.name+'.json')).read_text('utf-8-sig'))
cp = {}
for lib in manifest['libraries']:
    name = lib['name']
    if any(word in name for word in ['java-objc-bridge', 'linux', 'macos', 'windows-arm64', 'windows-x86']):
        continue
    jar = libs / lib['downloads']['artifact']['path']
    if not jar.is_file():
        raise FileNotFoundError(jar)
    key = ':'.join(name.split(':')[:2] + name.split(':')[3:])
    cp[key] = jar.as_posix()
cp['game'] = (src / (src.name+'.jar')).as_posix()
neo = libs / 'net/neoforged/neoforge' / args.version
compile_cp = [*(p.as_posix() for p in neo.glob('*.jar')),
              *(p.as_posix() for p in (libs/'net/minecraft/client').glob('1.21.1-*/client-*-srg.jar')),
              *cp.values()]
classes = out / 'classes'
classes.mkdir()
subprocess.run([java/'javac.exe', '-proc:none', '-encoding', 'UTF-8', '-cp', ';'.join(compile_cp),
                '-d', classes, *sorted(here.glob('*.java'))], check=True)
mods = game / 'mods'
mods.mkdir(parents=True)
if args.pack:
    for directory in ['mods', 'config', 'defaultconfigs', 'kubejs', 'ldlib2', 'datapacks', 'resourcepacks',
                      'patchouli_books', 'tlm_custom_pack', 'fancymenu_data', 'dragon-survival']:
        if (src/directory).is_dir():
            shutil.copytree(src/directory, game/directory, dirs_exist_ok=True,
                            ignore=shutil.ignore_patterns('*token*', '*credential*', '*account*', '*secret*',
                                                          '*session*', '*authentication*', '*.log', '*password*'))
    if (src/'defaultoptions.journal.json').is_file():
        shutil.copy2(src/'defaultoptions.journal.json', game)
with zipfile.ZipFile(mods/'acf_smoke.jar', 'w') as z:
    z.write(here/'neoforge.mods.toml', 'META-INF/neoforge.mods.toml')
    z.write(here/'async_chat_smoke.mixins.json', 'async_chat_smoke.mixins.json')
    for entry in classes.rglob('*.class'):
        z.write(entry, entry.relative_to(classes))
if args.fix:
    shutil.copy2(args.fix, mods)
    (out/'fix.sha256').write_text(hashlib.sha256(args.fix.read_bytes()).hexdigest())
(game/'options.txt').write_text('''version:3955
renderDistance:3
simulationDistance:5
guiScale:2
fullscreen:false
pauseOnLostFocus:false
soundCategory_master:0.0
maxFps:60
enableVsync:false
onboardAccessibility:false
skipMultiplayerWarning:true
showChatPreview:false
''', encoding='utf8')
(out/'natives').mkdir()
values = dict(natives_directory=(out/'natives').as_posix(), launcher_name='AsyncChatLab', launcher_version='1',
              version_name=src.name, classpath=';'.join(cp.values()), classpath_separator=';',
              library_directory=libs.as_posix(), auth_player_name='AsyncChatLab', game_directory=game.as_posix(),
              assets_root=(root/'assets').as_posix(), assets_index_name=manifest['assetIndex']['id'],
              auth_uuid='219fa581297c4c598d7ad0ce5c15c3ec', auth_access_token='0', clientid='0',
              auth_xuid='0', user_type='legacy', version_type='release')

def expand(value):
    for key, text in values.items():
        value = value.replace('$'+'{'+key+'}', text)
    if '${' in value:
        raise ValueError(value)
    return value

vm = ['-Xms512M', '-Xmx5G' if args.pack else '-Xmx2G', '-XX:ActiveProcessorCount=5',
      '-Dfile.encoding=UTF-8', '-Duser.language=en', '-Duser.country=US', '-Djava.awt.headless=false',
      '-Dhttp.proxyHost=127.0.0.1', '-Dhttp.proxyPort=1', '-Dhttps.proxyHost=127.0.0.1', '-Dhttps.proxyPort=1']
if args.allow_replay:
    vm.append('-Dacf.lab.allowReplay=true')
if args.extended:
    vm.append('-Dacf.lab.extended=true')
if args.lifecycle:
    vm.append('-Dacf.lab.lifecycle=true')
vm += [expand(s) for s in manifest['arguments']['jvm'] if isinstance(s, str)]
launch = [expand(s) for s in manifest['arguments']['game'] if isinstance(s, str)]
launch[launch.index('--fml.neoForgeVersion')+1] = args.version
launch += ['--quickPlayMultiplayer', f'127.0.0.1:{args.port}', '--width', '854', '--height', '480']
with (out/'runtime.log').open('wb') as log:
    proc = subprocess.Popen([java/'java.exe', *vm, manifest['mainClass'], *launch], cwd=game,
                            stdout=log, stderr=subprocess.STDOUT, creationflags=subprocess.CREATE_NO_WINDOW)
    (out/'pid').write_text(str(proc.pid))
    print('client', proc.pid, 'mods', len(list(mods.glob('*.jar'))), 'output', out, flush=True)
    result = proc.wait()
lines = (out/'runtime.log').read_text('utf-8', errors='replace').splitlines()
print('\n'.join(s for s in lines if 'ACF-LAB' in s))
summary = next((s for s in lines if 'ACF-LAB' in s and 'summary ' in s), '')
ok = 'messages=[acf_one, acf_two, acf_last]' in summary and 'peak=1 ' in summary
if args.fix:
    ok &= 'framesDuringSlow=0 ' not in summary
if args.extended:
    ok &= any('ACF-LAB' in s and 'extended-pass' in s for s in lines)
if args.lifecycle:
    ok &= any('ACF-LAB' in s and 'lifecycle-pass' in s for s in lines)
raise SystemExit(result or (0 if ok else 1))
