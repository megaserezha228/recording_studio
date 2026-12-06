import { api, login, logout, forget, changePassword } from './api.js';
import { el, field, textInput, action, submit, labels } from './ui.js';
import { orderPage, resetOrders } from './orders.js';
import { analyticsPage, auditPage, clientsPage, usersPage, resetAdmin } from './admin.js';

const main = document.querySelector('#main');
const rail = document.querySelector('#rail');
const dialog = document.querySelector('#modal');
const notice = document.querySelector('#notice');
let user;
let route = 'orders';
let revision = 0;
let noticeTimer;
const sections = [
  ['orders', 'Заказы', orderPage],
  ['clients', 'Клиенты', clientsPage],
  ['analytics', 'Аналитика', analyticsPage],
  ['users', 'Пользователи', usersPage, true],
  ['audit', 'Журнал аудита', auditPage, true]
];

function notify(text, error = false) {
  const inline = error && dialog.open ? dialog.querySelector('[data-dialog-error]') : null;
  if (inline) {
    inline.textContent = text;
    inline.hidden = false;
    return;
  }
  notice.textContent = text;
  notice.classList.toggle('error', error);
  notice.hidden = false;
  window.clearTimeout(noticeTimer);
  noticeTimer = window.setTimeout(() => { notice.hidden = true; }, error ? 8500 : 4000);
}

function handleError(error) {
  if (error.status === 401 && user) {
    signedOut();
    notify('Сессия истекла. Войдите снова.', true);
  } else {
    const message = error.correlationId ? error.message + ' · ID ' + error.correlationId : error.message;
    notify(message || 'Операцию не удалось выполнить', true);
  }
}

function run(handler) {
  return async (...args) => {
    try { await handler(...args); } catch (error) { handleError(error); }
  };
}

function submitForm(form, handler) {
  form.addEventListener('submit', run(async event => {
    event.preventDefault();
    const button = form.querySelector('button[type=submit]');
    if (button.disabled) return;
    button.disabled = true;
    try {
      await handler(new FormData(form));
    } finally {
      button.disabled = false;
    }
  }));
}

function close() { dialog.close(); }

dialog.addEventListener('close', () => {
  if (!dialog.open) dialog.replaceChildren();
});

function modal(title, content) {
  dialog.setAttribute('aria-labelledby', 'dialog-title');
  dialog.replaceChildren(el('div', { class: 'stack' },
    el('header', { class: 'page-title' }, el('h2', { id: 'dialog-title' }, title), action('Закрыть', close)),
    el('p', { class: 'error', 'data-dialog-error': '', role: 'alert', hidden: true }), content));
  if (!dialog.open) dialog.showModal();
}

function passwordForm(handler) {
  const form = el('form', { class: 'stack' },
    field('Текущий пароль', textInput('current', '', { type: 'password', required: true, autocomplete: 'current-password' })),
    field('Новый пароль', textInput('next', '', { type: 'password', required: true, minlength: 12, maxlength: 72, autocomplete: 'new-password' })),
    el('small', {}, 'От 12 символов, с заглавной и строчной буквами и цифрой.'),
    el('div', { class: 'actions' }, submit('Сменить пароль')));
  submitForm(form, async data => {
    user = await changePassword(data.get('current'), data.get('next'));
    close();
    notify('Пароль изменён');
    await render();
    if (handler) handler();
  });
  return form;
}

const leave = run(async () => {
  try { await logout(); } finally { signedOut(); }
});

function signedOut() {
  forget();
  user = undefined;
  route = 'orders';
  revision++;
  resetOrders();
  resetAdmin();
  close();
  renderLogin();
}

function showRail(active) {
  rail.hidden = !active;
  document.querySelector('#shell').classList.toggle('signed-in', active);
}

function renderLogin() {
  showRail(false);
  const form = el('form', { class: 'stack' },
    field('Логин (email)', textInput('email', '', { type: 'email', required: true, maxlength: 100, autocomplete: 'username' })),
    field('Пароль', textInput('password', '', { type: 'password', required: true, maxlength: 72, autocomplete: 'current-password' })),
    el('div', { class: 'actions' }, submit('Войти')));
  submitForm(form, async data => {
    await login(data.get('email'), data.get('password'));
    user = await api('/auth/me');
    notice.hidden = true;
    await render();
  });
  main.replaceChildren(el('section', { class: 'access panel stack' },
    el('div', { class: 'meter', 'aria-hidden': 'true' }, el('i'), el('i'), el('i')),
    el('h1', {}, 'Студия звукозаписи'), form));
}

async function render() {
  if (!user) { renderLogin(); return; }
  const stamp = ++revision;
  if (user.mustChangePassword) {
    showRail(false);
    main.replaceChildren(el('section', { class: 'access panel stack' },
      el('h1', {}, 'Смените пароль'), el('p', { class: 'muted' }, 'Для работы в студии замените временный пароль.'),
      passwordForm(), action('Выйти', leave)));
    return;
  }
  showRail(true);
  const admin = user.roles.includes('ADMIN');
  const editable = admin || user.roles.includes('EDITOR');
  const visible = sections.filter(([, , , restricted]) => !restricted || admin);
  const active = visible.find(([key]) => key === route) || visible[0];
  document.querySelector('#nav').replaceChildren(...visible.map(([key, title]) =>
    action(title, run(() => { route = key; return render(); }), '', { 'aria-current': key === active[0] ? 'page' : null })));
  document.querySelector('#account').replaceChildren(
    el('strong', {}, user.name),
    el('small', {}, user.roles.map(role => labels.roles[role]).join(' · ')),
    action('Сменить пароль', () => modal('Сменить пароль', passwordForm())),
    action('Выйти', leave));
  main.setAttribute('aria-busy', 'true');
  try {
    const page = await active[2]({ admin, editable, run, modal, close, notify, submitForm, reload: render });
    if (stamp === revision) main.replaceChildren(page);
  } finally {
    if (stamp === revision) main.removeAttribute('aria-busy');
  }
}

renderLogin();
