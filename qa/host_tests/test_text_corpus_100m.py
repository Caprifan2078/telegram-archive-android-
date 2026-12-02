#!/usr/bin/env python3
"""Production text and analytics stress: no private data, 64 MiB JVM heap."""
import os
from pathlib import Path
import tempfile, subprocess
root=Path(__file__).resolve().parents[2]
src=root/'app/src/main/java/org/openarchive/telegram'
jar=Path(os.environ['JSOUP_JAR']).resolve()
assert jar.is_file()
with tempfile.TemporaryDirectory() as out:
    subprocess.run(['javac','-encoding','UTF-8','-cp',str(jar),'-d',out,
                    *[str(src/name) for name in ['TelegramHtmlStream.java','ChatAnalytics.java','ChatTrends.java']],
                    str(root/'qa/host_tests/TextCorpus100MStress.java')],check=True)
    subprocess.run(['java','-Xmx64m','-Xss256k','-cp',out+os.pathsep+str(jar),
                    'org.openarchive.telegram.TextCorpus100MStress'],check=True,timeout=300)
