from pathlib import Path
import subprocess,os,zipfile,time,threading,json
root=Path.cwd();lab=root/'alpha9-lab';repo=root/'alpha9-work/cowboys-and-casters';reports=root/'alpha9-validation';jdk=root/'cnc-integration/runtime/jdk-25.0.5+8/bin'
cp=[str(p) for d in ['libraries','versions']for p in (lab/d).rglob('*.jar')]+[str(p) for p in (root/'repos/manual-deps').glob('*.jar')]+[str(repo/'build/libs/forager-paper-0.16.0-alpha.9.jar')]
classes=reports/'probe-classes';classes.mkdir(exist_ok=True)
subprocess.run([str(jdk/'javac'),'--release','25','-cp',os.pathsep.join(cp),'-d',str(classes),str(reports/'PatchProbe.java')],check=True)
with zipfile.ZipFile(lab/'plugins/PatchProbe.jar','w') as z:
 for f in classes.rglob('*.class'):z.write(f,f.relative_to(classes))
 z.writestr('plugin.yml','name: PatchProbe\nversion: 1\nmain: PatchProbe\napi-version: "26.3"\ndepend: [ForagerLostAges]\n')
import sys,shutil
shutil.copy2(repo/'build/libs/forager-paper-0.16.0-alpha.9.jar',lab/'plugins/forager-paper-0.16.0-alpha.9.jar')
for phase in (sys.argv[1:] or ['main','restart']):
 if phase=='main':
  import shutil
  shutil.rmtree(lab/'plugins/ForagerLostAges',ignore_errors=True)
  shutil.rmtree(lab/'Patch8Lab',ignore_errors=True)
  shutil.copytree(root/'patch8-lab/Patch8Lab',lab/'Patch8Lab')
 log=reports/f'paper-{phase}.log'
 with log.open('w') as out:
  p=subprocess.Popen([str(jdk/'java'),'-XX:ActiveProcessorCount=3','-Xms256M','-Xmx1600M',f'-Dpatch.phase={phase}','-Dterminal.jline=false','-Dterminal.ansi=false','-jar','paper.jar','--nogui'],cwd=lab,stdin=subprocess.PIPE,stdout=out,stderr=subprocess.STDOUT,text=True)
  try:p.wait(240)
  except subprocess.TimeoutExpired:p.terminate();p.wait(30);raise RuntimeError('Timeout '+log.read_text()[-3000:])
 result=json.loads((lab/f'patch-{phase}-results.json').read_text());(reports/f'{phase}-results.json').write_text(json.dumps(result,indent=2)+'\n');print(phase,'exit',p.returncode,'checks',len(result['checks']),'pass',result['pass'],flush=True)
 if not result['pass'] or p.returncode or 'FORAGER_SELFTEST_RESULT=PASS' not in log.read_text():raise RuntimeError(log.read_text()[-6000:])
