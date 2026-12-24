const {execSync}=require('child_process'),fs=require('fs');const P='com.omar.dftar';
const sh=c=>execSync(c,{encoding:'utf8',maxBuffer:1e8}).trim(),wait=ms=>new Promise(r=>setTimeout(r,ms));
const start=async()=>{sh(`adb shell am start -W -n ${P}/.MainActivity`);for(let i=0;i<30;i++){await wait(1000);try{sh(`adb shell pidof ${P}`);break}catch(e){}}await wait(6000)},stop=()=>sh(`adb shell am force-stop ${P}`);
async function ev(expr){const pid=sh(`adb shell pidof ${P}`);sh('adb forward --remove-all');sh(`adb forward tcp:9333 localabstract:webview_devtools_remote_${pid}`);
 const t=(await (await fetch('http://127.0.0.1:9333/json')).json()).find(x=>x.type==='page');const ws=new WebSocket(t.webSocketDebuggerUrl.replace(/ws:\/\/[^/]*/,'ws://127.0.0.1:9333'));await new Promise((a,b)=>{ws.onopen=a;ws.onerror=b});
 const r=await new Promise(a=>{ws.onmessage=m=>{const j=JSON.parse(m.data);if(j.id===1)a(j)};ws.send(JSON.stringify({id:1,method:'Runtime.evaluate',params:{expression:expr,awaitPromise:true,returnByValue:true}}))});ws.close();
 if(r.result.exceptionDetails)throw new Error(JSON.stringify(r.result.exceptionDetails));return r.result.result.value}
const SET=`new Promise((ok,ko)=>{localStorage.setItem('ota','keep');const r=indexedDB.open('ota',1);r.onupgradeneeded=()=>r.result.createObjectStore('s');r.onerror=ko;r.onsuccess=()=>{const t=r.result.transaction('s','readwrite');t.objectStore('s').put('keep','k');t.oncomplete=()=>{r.result.close();ok(1)}}})`;
const GET=`new Promise((ok,ko)=>{const r=indexedDB.open('ota',1);r.onupgradeneeded=()=>r.result.createObjectStore('s');r.onerror=ko;r.onsuccess=()=>{const q=r.result.transaction('s').objectStore('s').get('k');q.onsuccess=()=>{r.result.close();ok(JSON.stringify({ls:localStorage.getItem('ota'),idb:q.result||null,url:location.href,v:(document.querySelector('meta[name=dftar-version]')||{}).content||null,tabs:document.querySelectorAll('[id^=tab-]').length}))}}})`;
const check=async(n,f)=>{const g=JSON.parse(await ev(GET));console.log('RESULT',n,JSON.stringify(g));if(!f(g))throw new Error('FAIL '+n)};
(async()=>{
 sh('adb install old.apk');await start();await ev(SET);await wait(3000);await check('old apk',g=>g.url.includes('android_asset')&&!g.v);stop();
 sh('adb install -r new.apk');await start();await wait(12000);
 console.log('RESULT debug',await ev('JSON.stringify([dftarCanReload(),document.activeElement.tagName,navigator.onLine])'),sh(`adb shell run-as ${P} ls -laR files shared_prefs`),sh(`adb shell run-as ${P} cat shared_prefs/dftar-update.xml || true`).replace(/\n/g,' '),(await ev("fetch('https://raw.githubusercontent.com/orinkashi/reelstop/dftar-ota-test/test/v26.html').then(r=>r.status+' '+r.headers.get('etag'),e=>String(e))")));
 await check('updated by itself',g=>g.v==='26'&&g.url.startsWith('file:///data')&&g.ls==='keep'&&g.idb==='keep'&&g.tabs>=5);
 stop();await start();await check('restart',g=>g.v==='26'&&g.ls==='keep'&&g.idb==='keep');stop();
 fs.writeFileSync('bad.html','<meta name="dftar-version" content="30"><title>Dftar</title><script>throw 1</script></html>');
 sh('adb push bad.html /data/local/tmp/bad.html');sh('adb shell chmod 644 /data/local/tmp/bad.html');sh(`adb shell run-as ${P} cp /data/local/tmp/bad.html files/web/index.html`);
 for(let i=0;i<2;i++){await start();await check('broken start '+(i+1),g=>g.v==='30');stop()}
 await start();await check('back to good page',g=>g.v==='25'&&g.ls==='keep'&&g.idb==='keep'&&g.tabs>=5);
 console.log('RESULT ALL OK')})().catch(e=>{console.log('RESULT ERROR',e.stack||e);console.log('RESULT LOG',sh("adb logcat -d | grep -E 'FATAL|AndroidRuntime|dftar' | tail -40"));process.exit(1)});
