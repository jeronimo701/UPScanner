const endpoint = process.env.CDP_ENDPOINT || 'http://127.0.0.1:9226';
(async () => {
  const pages = await (await fetch(endpoint + '/json')).json();
  const page = pages.find(p => p.url === 'file:///android_asset/index.html');
  if (!page) throw new Error('UPScanner WebView not found');
  const socket = new WebSocket(page.webSocketDebuggerUrl);
  await new Promise((resolve, reject) => {
    socket.addEventListener('open', resolve, {once: true});
    socket.addEventListener('error', reject, {once: true});
  });
  try {
    const response = new Promise((resolve, reject) => {
      socket.addEventListener('message', event => {
        const value = JSON.parse(event.data);
        if (value.id !== 1) return;
        if (value.error || value.result.exceptionDetails) reject(value.error || value.result.exceptionDetails);
        else resolve(value.result.result.value);
      });
    });
    socket.send(JSON.stringify({id: 1, method: 'Runtime.evaluate', params: {
      expression: process.argv[2], returnByValue: true, userGesture: true,
    }}));
    console.log(JSON.stringify(await response));
  } finally { socket.close(); }
})().catch(error => { console.error(error); process.exitCode = 1; });
