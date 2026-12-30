import subprocess as sp,xml.etree.ElementTree as ET,concurrent.futures as cf
seen=set()
def fetch(p):
 g,a,v=p
 url='https://repo.maven.apache.org/maven2/'+g.replace('.','/')+'/'+a+'/'+v+'/'+a+'-'+v
 sp.check_call(['curl','-fsSL',url+'.jar','-O'])
 if not g.startswith('org.robolectric'):return []
 root=ET.fromstring(sp.check_output(['curl','-fsSL',url+'.pom']))
 return [tuple(x.findtext('{*}'+k) for k in ('groupId','artifactId','version')) for x in root.findall('./{*}dependencies/{*}dependency') if not x.findtext('{*}groupId').startswith('androidx')]
q=[('org.robolectric','robolectric','4.14.1'),('junit','junit','4.13.2'),('org.hamcrest','hamcrest-core','1.3'),('com.google.guava','failureaccess','1.0.2'),('org.ow2.asm','asm-tree','9.7.1'),('org.ow2.asm','asm-analysis','9.7.1')]
with cf.ThreadPoolExecutor(10) as ex:
 while q:
  seen.update(q)
  q=list({y for x in ex.map(fetch,q) for y in x}-seen)
for v in ['9-robolectric-4913185-2-i7','14-robolectric-10818077-i7','15-robolectric-12650502-i7']:
 sp.check_call(['curl','-fsSL',f'https://repo.maven.apache.org/maven2/org/robolectric/android-all-instrumented/{v}/android-all-instrumented-{v}.jar','-O'])
import zipfile,io,pathlib
for module in ['monitor/1.7.2/monitor-1.7.2','espresso/espresso-idling-resource/3.6.1/espresso-idling-resource-3.6.1']:
 aar=sp.check_output(['curl','-fsSL','https://dl.google.com/dl/android/maven2/androidx/test/'+module+'.aar'])
 pathlib.Path(module.split('/')[-1]+'.jar').write_bytes(zipfile.ZipFile(io.BytesIO(aar)).read('classes.jar'))
