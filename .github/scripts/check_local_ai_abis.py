#!/usr/bin/env python3
"""Check native ABI parity in a built local-AI APK; does not verify signing."""
import argparse
import zipfile


def issues(names, arm64_only=False, speech=False):
    expected = {'arm64-v8a'} if arm64_only else {'arm64-v8a', 'x86_64'}
    libs = {(p.split('/')[1], p.split('/')[2]) for p in names
            if p.startswith('lib/') and len(p.split('/')) == 3 and p.endswith('.so')}
    actual = {abi for abi, _ in libs}
    errors = []
    if actual != expected:
        errors.append(f'ABI mismatch: expected {sorted(expected)}, found {sorted(actual)}')
    for abi in sorted(expected):
        required = ['liblitertlm_jni.so']
        if speech:
            required.append('libsherpa-onnx-jni.so')
        for lib in required:
            if (abi, lib) not in libs:
                errors.append(f'Missing {abi}/{lib}')
    return errors


def main():
    p = argparse.ArgumentParser(description=__doc__)
    p.add_argument('apk')
    p.add_argument('--arm64-only', action='store_true')
    p.add_argument('--speech', action='store_true')
    a = p.parse_args()
    with zipfile.ZipFile(a.apk) as z:
        errors = issues(z.namelist(), a.arm64_only, a.speech)
    for e in errors:
        print(e)
    if not errors:
        print('Native ABI parity OK')
    return int(bool(errors))


if __name__ == '__main__':
    raise SystemExit(main())
