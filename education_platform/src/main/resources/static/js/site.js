function formatTime(value) {
  return new Intl.DateTimeFormat('ru-RU', {dateStyle:'medium',timeStyle:'short'}).format(new Date(value));
}
const menu = document.querySelector('#menu');
function toggleMenu(open) {
  document.querySelector('#side').classList.toggle('open', open);
  if (open) document.querySelector('#closeMenu').focus();
  else menu.focus();
  menu.setAttribute('aria-expanded', String(open));
  document.querySelector('#shade').hidden = !open;
}
menu?.addEventListener('click', () => toggleMenu(true));
document.querySelector('#closeMenu')?.addEventListener('click', () => toggleMenu(false));
document.querySelector('#shade')?.addEventListener('click', () => toggleMenu(false));
document.addEventListener('keydown', e => { if (menu?.getAttribute('aria-expanded') === 'true' && e.key === 'Escape') toggleMenu(false); });
document.querySelector('#eye')?.addEventListener('click', e => {
  const input = document.querySelector('[name=password]');
  input.type = input.type === 'password' ? 'text' : 'password';
  e.currentTarget.querySelector('use').setAttribute('href', '/images/icons.svg#' + (input.type === 'password' ? 'eye' : 'eye-off'));
  e.currentTarget.setAttribute('aria-label', input.type === 'password' ? 'Показать пароль' : 'Скрыть пароль');
});
document.querySelector('#back')?.addEventListener('click', () => history.back());
document.querySelectorAll('time').forEach(t => t.textContent = formatTime(t.dateTime));
document.querySelectorAll('.expand').forEach(row => {
  row.addEventListener('click', e => { if (!e.target.closest('button')) row.querySelector('button').click(); });
  row.querySelectorAll('td').forEach((cell,i) => cell.dataset.caption = document.querySelectorAll('thead th')[i].textContent);
});
document.querySelectorAll('[data-limit]').forEach(field => field.addEventListener('input', () => {
  field.setCustomValidity([...field.value].length > Number(field.dataset.limit) ? 'Максимум символов: '+field.dataset.limit : '');
}));
document.addEventListener('submit', event => {
  if (event.defaultPrevented) return;
  if (event.target.ariaBusy === 'true') event.preventDefault();
  else event.target.ariaBusy = 'true';
});
window.addEventListener('pageshow', event => {
  if (event.persisted) location.reload();
});

document.querySelectorAll('.lesson-theory pre').forEach(pre => {
  const box = document.createElement('figure');
  box.className = 'theory-example';
  const label = document.createElement('figcaption');
  label.textContent = pre.querySelector('.language-java') ? 'Java' : pre.querySelector('.language-sql') ? 'SQL' : 'Код';
  pre.tabIndex = 0;
  pre.replaceWith(box);
  box.append(label,pre);
});

const dialog = document.querySelector('#confirmation');
document.querySelector('#confirm')?.addEventListener('click', () => dialog.showModal());
document.querySelector('#cancel')?.addEventListener('click', () => dialog.close());
if (dialog?.querySelector('[role=alert]')) dialog.showModal();

if (window.BroadcastChannel) {
  const channel = new BroadcastChannel('kp-web-session');
  const logout = document.querySelector('form[action="/logout"]');
  if (logout) channel.onmessage = () => location.reload();
  if (document.querySelector('.authbox')) channel.postMessage('check');
}

const activity = document.querySelector('select[name=activity]');
activity?.addEventListener('change', () => activity.form.requestSubmit());
document.querySelector('.results tbody:has([aria-expanded=true])')?.scrollIntoView({block:'start'});
