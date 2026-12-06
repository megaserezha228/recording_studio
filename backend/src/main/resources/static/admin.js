import { api } from './api.js';
import { el, field, textInput, select, checkbox, action, submit, table, pager, labels, query, time } from './ui.js';

let userPage = 0;
let audit = { page: 0, q: '', sort: 'occurredAt', direction: 'desc' };

export function resetAdmin() {
  userPage = 0;
  audit = { page: 0, q: '', sort: 'occurredAt', direction: 'desc' };
}

function heading(title, button) {
  return el('header', { class: 'page-title' }, el('h1', {}, title), button);
}

export async function clientsPage(ctx) {
  const values = await api('/clients');
  return el('section', { class: 'page' }, heading('Клиенты',
    ctx.admin && action('Новый клиент', () => clientDialog(ctx), 'primary')),
    table(['Клиент', 'Роль', 'Email', 'Телефон', 'Доступность'], values.map(client => [
      ctx.admin ? action(client.name, () => clientDialog(ctx, client), 'link') : client.name,
      labels.clientRole[client.role], client.email, client.phone, client.active ? 'Активен' : 'Отключён'
    ])));
}

function clientDialog(ctx, value = {}) {
  const form = el('form', { class: 'stack' }, el('div', { class: 'fields' },
    field('Имя или название', textInput('name', value.name, { required: true, maxlength: 100 })),
    field('Email', textInput('email', value.email, { type: 'email', required: true, maxlength: 100 })),
    field('Телефон', textInput('phone', value.phone, { type: 'tel', required: true, maxlength: 20 })),
    field('Роль клиента', select('role', labels.clientRole, value.role)),
    field('Активен', checkbox('active', value.active ?? true), 'check')),
    el('div', { class: 'actions' }, submit('Сохранить')));
  ctx.submitForm(form, async data => {
    await api('/clients' + (value.id ? '/' + value.id : ''), {
      method: value.id ? 'PUT' : 'POST',
      body: { ...Object.fromEntries(data), active: data.has('active') }
    });
    ctx.close();
    await ctx.reload();
    ctx.notify('Клиент сохранён');
  });
  ctx.modal(value.id ? 'Редактировать клиента' : 'Новый клиент', form);
}

export async function analyticsPage() {
  const data = await api('/analytics/summary');
  const metrics = [
    ['Всего заказов', data.total],
    ['Активные', data.active],
    ['В архиве', data.archived],
    ['С предоплатой', data.withDeposit],
    ['Средняя длительность', new Intl.NumberFormat('ru-RU', { maximumFractionDigits: 2 }).format(data.averageHours) + ' ч']
  ];
  return el('section', { class: 'page' }, heading('Аналитика'),
    el('div', { class: 'cards' }, metrics.map(([label, total]) => el('div', { class: 'card' },
      el('small', {}, label), el('strong', { class: 'stat-number' }, total)))),
    el('div', { class: 'cards' },
      group('По клиентам', data.byClient), group('По статусам', data.byStatus, labels.status),
      group('По стоимости', data.byPriceBand, labels.priceBand)));
}

function group(title, values, names = {}) {
  return el('section', { class: 'stack' }, el('h2', {}, title),
    el('div', { class: 'panel stack' }, values.map(value => el('div', { class: 'pagination' },
      el('span', {}, names[value.label] || value.label), el('strong', {}, value.total)))));
}

export async function usersPage(ctx) {
  const result = await api('/admin/users?' + query({ page: userPage, size: 20 }));
  return el('section', { class: 'page' }, heading('Пользователи', action('Новый пользователь', () => userDialog(ctx), 'primary')),
    table(['Имя', 'Логин', 'Роли', 'Состояние', 'Пароль'], result.items.map(user => [
      action(user.name, () => userDialog(ctx, user), 'link'), user.email,
      user.roles.map(role => labels.roles[role]).join(', '),
      user.active ? (user.mustChangePassword ? 'Смена пароля' : 'Активен') : 'Отключён',
      action('Сбросить', () => resetDialog(ctx, user))
    ])), pager(result, ctx.run(page => { userPage = page; return ctx.reload(); })));
}

function temporaryField() {
  const password = textInput('temporaryPassword', '', { type: 'text', required: true, minlength: 12, maxlength: 72,
    autocomplete: 'off', spellcheck: 'false' });
  return el('div', { class: 'stack' }, field('Временный пароль', password), el('div', { class: 'actions' },
    action('Сгенерировать', () => {
      const entropy = crypto.getRandomValues(new Uint8Array(16));
      password.value = 'Studio1-' + Array.from(entropy, byte => byte.toString(16).padStart(2, '0')).join('');
      password.select();
    })));
}

function userDialog(ctx, value = {}) {
  const roles = Object.entries(labels.roles).map(([role, label]) => {
    const box = checkbox('roles', value.roles?.includes(role) ?? role === 'VIEWER', { value: role });
    return field(label, box, 'check');
  });
  const form = el('form', { class: 'stack' },
    el('div', { class: 'fields' },
      field('Имя', textInput('name', value.name, { required: true, maxlength: 100 })),
      field('Логин (email)', textInput('email', value.email, { type: 'email', required: true, maxlength: 100 })),
      field('Активен', checkbox('active', value.active ?? true), 'check')),
    el('fieldset', { class: 'panel inline' }, el('legend', {}, 'Роли'), roles),
    !value.id && temporaryField(), el('div', { class: 'actions' }, submit('Сохранить')));
  ctx.submitForm(form, async data => {
    const user = { name: data.get('name'), email: data.get('email'), roles: data.getAll('roles'), active: data.has('active') };
    await api('/admin/users' + (value.id ? '/' + value.id : ''), {
      method: value.id ? 'PUT' : 'POST',
      body: value.id ? user : { user, temporaryPassword: data.get('temporaryPassword') }
    });
    ctx.close();
    await ctx.reload();
    ctx.notify('Пользователь сохранён');
  });
  ctx.modal(value.id ? 'Редактировать пользователя' : 'Новый пользователь', form);
}

function resetDialog(ctx, user) {
  const form = el('form', { class: 'stack' }, el('p', {}, user.email), temporaryField(),
    el('div', { class: 'actions' }, submit('Установить временный пароль')));
  ctx.submitForm(form, async data => {
    await api('/admin/users/' + user.id + '/reset-password', {
      method: 'POST', body: { temporaryPassword: data.get('temporaryPassword') }
    });
    ctx.close();
    ctx.notify('Временный пароль установлен');
    await ctx.reload();
  });
  ctx.modal('Сброс пароля', form);
}

export async function auditPage(ctx) {
  const result = await api('/admin/audit?' + query({ size: 20, ...audit }));
  const form = el('form', { class: 'panel toolbar' },
    field('Поиск по журналу', textInput('q', audit.q, { placeholder: 'Логин, событие или Correlation ID', maxlength: 200 }), 'search'),
    field('Сортировать по', select('sort', { occurredAt: 'Время', type: 'Событие', user: 'Пользователь' }, audit.sort)),
    field('Порядок', select('direction', { desc: 'По убыванию', asc: 'По возрастанию' }, audit.direction)), submit('Применить'));
  ctx.submitForm(form, data => {
    audit = { ...Object.fromEntries(data), page: 0 };
    return ctx.reload();
  });
  return el('section', { class: 'page' }, heading('Журнал аудита'), form, table(
    ['Время', 'Пользователь', 'Событие', 'Сущность', 'Описание', 'Correlation ID'],
    result.items.map(event => [time(event.occurredAt), event.user || 'Система', event.type,
      el('div', {}, event.entityType, event.entityId && el('div', { class: 'muted' }, event.entityId)),
      event.description, el('code', {}, event.correlationId)])),
  pager(result, ctx.run(page => { audit.page = page; return ctx.reload(); })));
}
