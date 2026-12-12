"""Build the K40 compatibility library and a flashable module ZIP."""
import argparse
import os
import subprocess
import sys
import zipfile
from pathlib import Path

src = Path(__file__).resolve().parent
root = src.parent
module = root / 'module'
build = src / 'build'
build.mkdir(exist_ok=True)
parser = argparse.ArgumentParser()
parser.add_argument('--library-only', action='store_true')
parser.add_argument('--sdk', default=os.getenv('ANDROID_HOME'), type=Path)
parser.add_argument('--ndk', default=os.getenv('ANDROID_NDK_HOME'), type=Path)
args = parser.parse_args()
if not args.sdk or not args.ndk:
    parser.error('Set Android SDK and NDK paths')
host = {'win32': 'windows', 'linux': 'linux', 'darwin': 'darwin'}[sys.platform]
tools = args.ndk.resolve() / 'toolchains/llvm/prebuilt' / (host + '-x86_64') / 'bin'
android = args.sdk.resolve() / 'platforms/android-34/android.jar'
d8 = args.sdk.resolve() / 'build-tools/35.0.0' / ('d8.bat' if host == 'windows' else 'd8')

def run(*cmd):
    subprocess.run(cmd, cwd=build, check=True)

classes = build / 'classes'
classes.mkdir(exist_ok=True)
for file in classes.rglob('*.class'):
    file.unlink()
run('javac', '-encoding', 'UTF-8', '--release', '8', '-cp', android, '-d', classes,
    src / 'Compat.java', *sorted((src / 'shared/local/esim').glob('*.java')))
run('jar', 'cf', 'compat.jar', '-C', classes, '.')
run(d8, '--release', '--min-api', '33', '--lib', android, '--output', build, 'compat.jar')
dex = (build / 'classes.dex').read_bytes()
(build / 'dex.h').write_text('alignas(16) static unsigned char dex[] = {' +
                            ','.join(map(str, dex)) + '};\n', encoding='ascii')
lib = module / 'zygisk/arm64-v8a.so'
lib.parent.mkdir(exist_ok=True)
run(tools / ('clang++.exe' if host == 'windows' else 'clang++'),
    '--target=aarch64-linux-android33', '-std=c++17', '-Oz', '-shared', '-fPIC',
    '-fvisibility=hidden', '-fvisibility-inlines-hidden', '-fno-rtti', '-fno-exceptions',
    '-nostdlib++', '-fno-threadsafe-statics', '-Wall', '-Wextra', '-Werror', '-Wl,-z,defs,-z,max-page-size=16384',
    '-s', '-I.', src / 'module.cpp', '-llog', '-o', lib)
if args.library_only:
    sys.exit(0)
version = next(line.split('=')[1] for line in (module / 'module.prop').read_text().splitlines()
               if line.startswith('version='))
package = root / ('XiaomiEsimLPA-' + version + '.zip')
with zipfile.ZipFile(package, 'w', zipfile.ZIP_DEFLATED) as archive:
    for path in sorted(module.rglob('*')):
        if not path.is_file():
            continue
        data = path.read_bytes()
        if path.suffix not in ('.apk', '.so'):
            data = data.replace(b'\r\n', b'\n')
        archive.writestr(path.relative_to(module).as_posix(), data)
with zipfile.ZipFile(package) as archive:
    if archive.testzip() or archive.read('zygisk/arm64-v8a.so') != lib.read_bytes():
        raise RuntimeError('Module ZIP verification failed')
print(package)
