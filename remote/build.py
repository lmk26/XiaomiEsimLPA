"""Build the opt-in K40 module from the checked-in overlay and library."""
import argparse
import os
from pathlib import Path
import secrets
import subprocess
import zipfile

src = Path(__file__).resolve().parent
root = src.parent
parser = argparse.ArgumentParser()
parser.add_argument('--sdk', type=Path, default=os.getenv('ANDROID_HOME'), required=not os.getenv('ANDROID_HOME'))
sdk = parser.parse_args().sdk.resolve()

signing = src / 'signing'
signing.mkdir(exist_ok=True, mode=0o700)
key = signing / 'remote.p12'
password = signing / 'password'
versions = dict(line.split('=', 1) for line in (src / 'version.properties').read_text().splitlines()
                if line and not line.startswith('#'))
out = root / f"XiaomiEsimLPA-{versions['moduleVersion']}.zip"
product = 'system/product/'
apk = product + 'priv-app/EsimRemote/EsimRemote.apk'

def run(*args):
    subprocess.run(args, check=True)

if not key.exists():
    with password.open('x') as stream:
        stream.write(secrets.token_hex(32))
    run('keytool', '-genkeypair', '-keystore', key, '-storepass:file', password,
        '-alias', 'remote', '-keyalg', 'RSA', '-keysize', '3072', '-validity', '10000',
        '-dname', 'CN=Local eSIM Remote')

env = dict(os.environ, ANDROID_HOME=str(sdk))
wrapper = [str(src / 'gradlew.bat')] if os.name == 'nt' else ['sh', str(src / 'gradlew')]
subprocess.run([*wrapper, 'packageRemoteModule'], cwd=src, env=env, check=True)
signed = src / 'app/build/outputs/apk/release/app-release.apk'
with zipfile.ZipFile(out) as z:
    expected = {p.relative_to(root / 'module').as_posix()
                for p in (root / 'module').rglob('*') if p.is_file()}
    expected.update({apk, product + 'etc/permissions/privapp-permissions-esimremote.xml'})
    files = [item.filename for item in z.infolist() if not item.is_dir()]
    if (z.testzip() or sorted(files) != sorted(expected) or z.read(apk) != signed.read_bytes()
            or f"version={versions['moduleVersion']}\n".encode() not in z.read('module.prop')
            or f"versionCode={versions['moduleVersionCode']}\n".encode() not in z.read('module.prop')
            or b'abort ' not in z.read('customize.sh')):
        raise RuntimeError('Remote module ZIP verification failed')
print(out)
