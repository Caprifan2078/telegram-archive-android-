#!/usr/bin/env python3
"""Public Cyrillic OCR benchmark, CC BY 4.0 dataset; no personal archives.
Source: https://huggingface.co/datasets/Foximaz/russian_ocr_small
Underlying handwriting: constantinwerner/cyrillic-handwriting-dataset.
Printed: nvidia/OCR-Synthetic-Multilingual-v1.
Download only bounded test rows, score original references, no OCR-derived labels.
"""
import json, os, random, subprocess, tempfile, time, unicodedata
from pathlib import Path
from urllib.request import urlopen, Request
from urllib.parse import urlencode

DATASET='Foximaz/russian_ocr_small'
SERVER='https://datasets-server.huggingface.co'
def download(url,limit):
    with urlopen(Request(url,headers={'User-Agent':'ArchiveQA/1.0'}),timeout=30) as response:
        payload=response.read(limit+1)
        if len(payload)>limit: raise ValueError('Response too large')
        return payload
def api(endpoint,**params):
    return json.loads(download(SERVER+'/'+endpoint+'?'+urlencode(params),16*1024*1024))
def norm(text):
    return ' '.join(unicodedata.normalize('NFC',text).split())
def distance(a,b):
    prev=list(range(len(b)+1))
    for i,x in enumerate(a,1):
        curr=[i]
        for j,y in enumerate(b,1):curr.append(min(curr[-1]+1,prev[j]+1,prev[j-1]+(x!=y)))
        prev=curr
    return prev[-1]
def main():
    splits=api('splits',dataset=DATASET)['splits']
    report={'source':DATASET,'engine':subprocess.check_output(['tesseract','--version'],text=True).splitlines()[0],'groups':[]}
    for config in ('handwriting','printed'):
        options=[s for s in splits if s['config']==config]
        if not options: raise RuntimeError('Missing '+config)
        split=next((s['split'] for s in options if s['split']=='test'),options[0]['split'])
        rows=api('rows',dataset=DATASET,config=config,split=split,offset=0,length=50)['rows']
        if len(rows)<50: raise RuntimeError('Too few rows: '+config)
        stats=dict(config=config,split=split,images=0,chars=0,words=0,char_edits=0,word_edits=0,empty=0,exact=0,ocr_seconds=0)
        with tempfile.TemporaryDirectory() as tmp:
            for entry in rows:
                row=entry['row']; ref=norm(row['text'])
                if not ref: raise RuntimeError('Empty reference')
                image=row['image']
                if not isinstance(image,dict) or not image.get('src'): raise RuntimeError('Missing image URL')
                raw=download(image['src'],16*1024*1024)
                p=Path(tmp)/'sample';p.write_bytes(raw)
                start=time.monotonic()
                # line mode for handwriting crops; automatic block mode for printed samples.
                result=subprocess.run(['tesseract',str(p),'stdout','-l','rus+eng','--psm','7' if config=='handwriting' else '6'],capture_output=True,text=True,timeout=30,env={**os.environ,'OMP_THREAD_LIMIT':'1'})
                if result.returncode:raise RuntimeError('OCR failed: '+result.stderr[:200])
                out=norm(result.stdout)
                stats['ocr_seconds']+=time.monotonic()-start
                stats['images']+=1;stats['chars']+=len(ref);stats['words']+=len(ref.split())
                stats['char_edits']+=distance(ref,out);stats['word_edits']+=distance(ref.split(),out.split())
                stats['empty']+=not out;stats['exact']+=out==ref
        stats['cer']=stats['char_edits']/stats['chars'];stats['wer']=stats['word_edits']/stats['words']
        report['groups'].append(stats)
        print(json.dumps(stats,ensure_ascii=False),flush=True)
    Path('ocr-public-results.json').write_text(json.dumps(report,ensure_ascii=False,indent=2))
if __name__=='__main__':main()
