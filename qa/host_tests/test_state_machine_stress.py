#!/usr/bin/env python3
from pathlib import Path
import tempfile, subprocess
root=Path(__file__).resolve().parents[2]
src=root/'app/src/main/java/org/openarchive/telegram'
with tempfile.TemporaryDirectory() as out:
    subprocess.run(['javac','-encoding','UTF-8','-d',out,str(src/'HistoryPagePolicy.java'),str(src/'MediaWorkQueue.java'),str(root/'qa/host_tests/StateMachineStress.java')],check=True)
    subprocess.run(['java','-Xmx32m','-cp',out,'org.openarchive.telegram.StateMachineStress'],check=True)
