from pathlib import Path
import os
import shutil
import subprocess
import time

root = Path(__file__).resolve().parents[1]
sdk = Path(os.environ.get('ANDROID_HOME', str(Path.home() / 'Library/Android/sdk')))
adb = shutil.which('adb') or str(sdk / 'platform-tools/adb')
names = {'canvas', 'brush-size', 'drawing', 'eraser', 'new-confirmation', 'image-background', 'saved-image', 'import-error'}
out = root / 'docs/screenshots'
out.mkdir(parents=True, exist_ok=True)
subprocess.run([adb, 'shell', 'run-as', 'com.example.drawingandfun.verification', 'rm', '-rf', 'files/screenshots'], capture_output=True)
log = root / 'build/screenshot-test.log'
log.parent.mkdir(exist_ok=True)
with log.open('w') as stream:
    process = subprocess.Popen([str(root / 'gradlew'), *(['--project-cache-dir', os.environ['DRAWING_CACHE_DIR']] if 'DRAWING_CACHE_DIR' in os.environ else []), *(['-PbuildRoot=' + os.environ['DRAWING_BUILD_DIR']] if 'DRAWING_BUILD_DIR' in os.environ else []), 'connectedDebugAndroidTest', '-PisolatedTests', '-Pandroid.testInstrumentationRunnerArguments.class=com.example.drawingandfun.DrawingFlowTest,com.example.drawingandfun.DrawingStorageTest', '--rerun-tasks', '--console=plain'], cwd=root, stdout=stream, stderr=subprocess.STDOUT)
    remaining = set(names)
    while process.poll() is None:
        for name in tuple(remaining):
            result = subprocess.run([adb, 'exec-out', 'run-as', 'com.example.drawingandfun.verification', 'cat', f'files/screenshots/{name}.png'], capture_output=True)
            if result.stdout.startswith(b'\x89PNG') and result.stdout.endswith(b'IEND\xaeB`\x82'):
                (out / f'{name}.png').write_bytes(result.stdout)
                remaining.remove(name)
                print(f'Captured {name}', flush=True)
        time.sleep(.2)
if process.returncode or remaining:
    raise SystemExit(f'Test failed or screenshots missing: {sorted(remaining)}. See {log}')
print('All screenshots refreshed; emulator tests passed.')
