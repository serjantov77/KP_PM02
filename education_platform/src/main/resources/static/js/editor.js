const code = document.querySelector('#code');
const notice = document.querySelector('#validation');
function changed() {
  document.querySelector('#count').textContent = [...code.value].length + ' / 10 000 символов';
  notice.hidden = true;
}
changed();
code.addEventListener('input', changed);
code.form.addEventListener('submit', event => {
  if (!code.value.trim() || [...code.value].length > 10000) {
    event.preventDefault();
    notice.textContent = 'Введите непустое решение длиной до 10 000 символов.';
    notice.hidden = false;
  }
});
let editor;
if (window.monaco) {
  window.MonacoEnvironment = {getWorker: () => new Worker('/js/monaco.worker.js')};
  const host = document.querySelector('#monaco');
  host.hidden = false;
  try {
    editor = monaco.editor.create(host, {
      value: code.value, language: code.dataset.lang.toLowerCase(), theme: 'vs-dark',
      automaticLayout: true, minimap: {enabled:false}, fontSize:14, lineHeight:23, tabSize:2,
      scrollBeyondLastLine:false, wordWrap:'on', tabFocusMode:true, ariaLabel:'Редактор решения'
    });
    editor.onDidChangeModelContent(() => { code.value = editor.getValue(); changed(); });
    code.hidden = true;
  } catch {
    host.hidden = true;
  }
}
// Keep one immutable form (including the UUID) until the server confirms the result.
const form = code.form;
const retry = document.querySelector('#retry');
const uncertain = document.querySelector('#uncertain');
const send = form.querySelector('button');
const feedback = document.querySelector('#feedback');
async function submit(data) {
  send.disabled = retry.disabled = true;
  code.readOnly = true;
  editor?.updateOptions({readOnly:true});
  send.querySelector('span').textContent = 'Проверяем…';
  uncertain.hidden = true;
  feedback.querySelector('[role=status]')?.remove();
  try {
    const response = await fetch(form.action, {method:'POST', body:data, signal:AbortSignal.timeout(30000)});
    if (new URL(response.url).pathname === '/login') return location.replace('/login');
    if (response.status >= 500) throw new Error();
    const page = new DOMParser().parseFromString(await response.text(), 'text/html');
    if (!response.ok) {
      notice.textContent = page.querySelector('section p')?.textContent || 'Проверьте данные и обновите страницу.';
      notice.hidden = false;
    } else {
      const result = page.querySelector('#feedback');
      if (!result?.querySelector('[role=status]')) throw new Error();
      form.elements.key.value = page.querySelector('[name=key]').value;
      result.querySelectorAll('time').forEach(t => t.textContent = formatTime(t.dateTime));
      feedback.replaceChildren(...result.childNodes);
    }
    editor?.updateOptions({readOnly:false});
    code.readOnly = send.disabled = false;
    retry.onclick = null;
  } catch {
    retry.onclick = () => submit(data);
    retry.disabled = false;
    uncertain.hidden = false;
  } finally {
    send.querySelector('span').textContent = 'Отправить решение';
  }
}
form.addEventListener('submit', event => {
  if (event.defaultPrevented || !window.fetch || !AbortSignal.timeout) return;
  event.preventDefault();
  if (!send.disabled) submit(new URLSearchParams(new FormData(form)));
});
