"""Build the version-aligned Paper artifacts from the verified alpha.4 release."""
from pathlib import Path
from zipfile import ZipFile, ZIP_DEFLATED, ZipInfo
import hashlib, json, subprocess, sys
base,out=map(Path,sys.argv[1:])
out.mkdir(parents=True,exist_ok=True)
paths={'paper':('jar','4c632b915a660ebfbf33aeed721758fe3b26bf4ff374202ce116a0d5012bed51'),'resource-pack':('zip','efeba41812440609303121d5ef4a92377c68ae5e7629e70a2468a69f3b569e7d')}
for artifact,(suffix,expected) in paths.items():
    source=base/f'forager-{artifact}-0.16.0-alpha.4.{suffix}'
    target=out/f'forager-{artifact}-0.16.0-alpha.5.{suffix}'
    if hashlib.sha256(source.read_bytes()).hexdigest()!=expected:raise ValueError(f'Unexpected base: {source}')
    with ZipFile(source) as zin, ZipFile(target,'w',ZIP_DEFLATED,compresslevel=6) as zout:
        for info in zin.infolist():
            data=zin.read(info)
            if info.filename in ('plugin.yml','config.yml','META-INF/MANIFEST.MF'):
                data=data.replace(b'0.16.0-alpha.4',b'0.16.0-alpha.5')
            elif artifact=='resource-pack' and info.filename=='pack.mcmeta':
                m=json.loads(data);m['pack']['description']='FORAGER: The Lost Ages | Paper resource pack 0.16.0-alpha.5'
                data=(json.dumps(m,indent=2)+'\n').encode()
            zout.writestr(ZipInfo(info.filename),data,compress_type=ZIP_DEFLATED)
    with ZipFile(target) as z:assert z.testzip() is None
subprocess.run([sys.executable,str(Path(__file__).with_name('repair_datapack.py')),str(base/'forager-datapack-0.16.0-alpha.1.zip'),str(out/'forager-datapack-0.16.0-alpha.5.zip')],check=True)
