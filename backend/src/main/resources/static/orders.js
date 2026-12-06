import { api } from './api.js';
import { el, field, textInput, select, checkbox, action, submit, table, pager, badges, labels, query, rubles, date, time } from './ui.js';

const statuses = {
  CREATED: ['CONFIRMED', 'CANCELLED'], CONFIRMED: ['IN_PROGRESS', 'CANCELLED'],
  IN_PROGRESS: ['COMPLETED', 'CANCELLED'], COMPLETED: [], CANCELLED: []
};
const sortFields = { recordingDate: 'Дата записи', title: 'Название', price: 'Стоимость', hours: 'Часы', createdAt: 'Создание', code: 'Код' };
const options = (values, placeholder) => [['', placeholder], ...Object.entries(values)];
let filters = { page: 0, size: 20, archive: 'ACTIVE', sort: 'recordingDate', direction: 'desc' };
let selected = new Set();

export function resetOrders() {
  filters = { page: 0, size: 20, archive: 'ACTIVE', sort: 'recordingDate', direction: 'desc' };
  selected.clear();
}

export async function orderPage(ctx) {
  const { editable, admin, run, modal, reload, notify } = ctx;
  const [clients, result] = await Promise.all([api('/clients'), api('/orders?' + query(filters))]);
  if (result.pages > 0 && filters.page >= result.pages) {
    filters.page = result.pages - 1;
    return orderPage(ctx);
  }

  function changeFilters(next) {
    filters = { size: 20, ...next };
    selected.clear();
    return reload();
  }

  const search = field('Поиск', textInput('q', filters.q, { placeholder: 'Код, название или клиент', maxlength: 200 }), 'search');
  const scope = field('Показывать', select('archive', { ACTIVE: 'Активные', ARCHIVED: 'Архив', ALL: 'Все' }, filters.archive));
  const orderBy = field('Сортировать по', select('sort', sortFields, filters.sort));
  const direction = field('Порядок', select('direction', { desc: 'По убыванию', asc: 'По возрастанию' }, filters.direction));
  const advanced = el('details', {
    class: 'filters', open: Boolean(filters.clientId || filters.status || filters.type || filters.priority ||
      filters.depositPaid || filters.priceBand || filters.tag || filters.hours || filters.size !== 20)
  }, el('summary', {}, 'Дополнительные фильтры'),
  el('div', { class: 'fields filters' },
    field('Клиент', select('clientId', [['', 'Все клиенты'], ...clients.map(c => [c.id, c.name])], filters.clientId)),
    field('Статус', select('status', options(labels.status, 'Любой'), filters.status)),
    field('Тип записи', select('type', options(labels.type, 'Любой'), filters.type)),
    field('Приоритет', select('priority', options(labels.priority, 'Любой'), filters.priority)),
    field('Предоплата', select('depositPaid', [['', 'Любая'], ['true', 'Внесена'], ['false', 'Не внесена']], filters.depositPaid)),
    field('Стоимость', select('priceBand', options(labels.priceBand, 'Любая'), filters.priceBand)),
    field('Тег', textInput('tag', filters.tag, { maxlength: 32 })),
    field('Сравнение длительности', select('comparison', [['', 'Равно'], ['LT', 'Меньше'], ['LTE', 'Не больше'],
      ['GT', 'Больше'], ['GTE', 'Не меньше']], filters.comparison)),
    field('Часы', textInput('hours', filters.hours, { type: 'number', min: 1, max: 12 })),
    field('На странице', select('size', [['10', '10'], ['20', '20'], ['50', '50'], ['100', '100']], filters.size))));
  const form = el('form', { class: 'panel', onsubmit: run(event => {
    event.preventDefault();
    const next = Object.fromEntries(new FormData(form));
    if (!next.hours) delete next.comparison;
    return changeFilters({ ...next, size: Number(next.size), page: 0 });
  }) }, el('div', { class: 'toolbar' }, search, scope, orderBy, direction, submit('Применить'),
    action('Сбросить', run(() => { resetOrders(); return reload(); }))), advanced);

  const pickText = el('span', { class: 'muted' }, 'Выбрано: ' + selected.size);
  const batch = action('Массовая операция', () => bulkDialog(ctx), '', { disabled: !selected.size });
  const picks = [];
  const all = checkbox('all', false, { 'aria-label': 'Выбрать заказы на странице', disabled: !result.items.length });
  function updateSelection() {
    const count = picks.filter(box => box.checked).length;
    all.checked = picks.length > 0 && count === picks.length;
    all.indeterminate = count > 0 && count < picks.length;
    pickText.textContent = 'Выбрано: ' + selected.size;
    batch.disabled = !selected.size;
  }
  all.addEventListener('change', () => {
    picks.forEach(box => {
      box.checked = all.checked;
      if (all.checked) selected.add(box.value); else selected.delete(box.value);
    });
    updateSelection();
  });
  const headers = ['Заказ', 'Клиент', 'Статус', 'Дата записи', 'Часы', 'Стоимость'];
  if (editable) headers.unshift(all);
  const rows = result.items.map(order => {
    const row = [
      el('div', {}, action(order.title, run(() => details(ctx, order.id, clients)), 'link'),
        el('div', { class: 'muted' }, order.code + (order.archived ? ' · Архив' : ''))),
      order.client, badges(labels.status[order.status], order.status), date(order.recordingDate), order.hours, rubles.format(order.price)
    ];
    if (editable) {
      const box = checkbox('order', selected.has(order.id), {
        value: order.id, 'aria-label': 'Выбрать заказ ' + order.code,
        onchange: () => { if (box.checked) selected.add(order.id); else selected.delete(order.id); updateSelection(); }
      });
      picks.push(box);
      row.unshift(box);
    }
    return row;
  });
  updateSelection();
  const toolbar = el('div', { class: 'actions' },
    action('Экспорт CSV', run(async () => {
      const blob = await api('/orders/export?' + query(filters));
      const link = el('a', { href: URL.createObjectURL(blob), download: 'recording-orders.csv' });
      document.body.append(link);
      link.click();
      link.remove();
      window.setTimeout(() => URL.revokeObjectURL(link.href), 5000);
    })),
    editable && action('Импорт CSV', () => importDialog(ctx)),
    editable && action('Новый заказ', () => orderDialog(ctx, clients), 'primary', { disabled: !clients.some(c => c.active) }));
  return el('section', { class: 'page' },
    el('header', { class: 'page-title' }, el('h1', {}, 'Заказы'), toolbar),
    form, editable && el('div', { class: 'actions' }, pickText, batch),
    table(headers, rows, 'По этим параметрам заказов нет'),
    pager(result, run(page => { filters.page = page; return reload(); })));
}

function today() {
  const now = new Date();
  now.setMinutes(now.getMinutes() - now.getTimezoneOffset());
  return now.toISOString().slice(0, 10);
}

function orderDialog(ctx, clients, order) {
  const args = order || {};
  const allowedClients = clients.filter(value => value.active || value.id === args.clientId);
  const allowedStatuses = order ? [order.status, ...statuses[order.status]] : ['CREATED'];
  const form = el('form', { class: 'stack' },
    el('div', { class: 'fields' },
      field('Код заказа', textInput('code', args.code, { required: true, maxlength: 40, pattern: '[A-Z0-9][A-Z0-9_\\-]{0,39}' })),
      field('Название', textInput('title', args.title, { required: true, maxlength: 200 })),
      field('Клиент', select('clientId', allowedClients.map(c => [c.id, c.name]), args.clientId, { required: true })),
      field('Статус', select('status', allowedStatuses.map(key => [key, labels.status[key]]), args.status)),
      field('Тип записи', select('type', labels.type, args.type)),
      field('Приоритет', select('priority', labels.priority, args.priority || 'MEDIUM')),
      field('Дата записи', textInput('recordingDate', args.recordingDate || today(), { type: 'date', required: true })),
      field('Длительность, ч', textInput('hours', args.hours || 1, { type: 'number', min: 1, max: 12, required: true })),
      field('Теги через запятую', textInput('tags', args.tags?.join(', ') || ''), 'wide'),
      field('Описание', el('textarea', { name: 'description', required: true, maxlength: 4000 }, args.description || ''), 'wide'),
      field('Предоплата внесена', checkbox('depositPaid', args.depositPaid), 'check')),
    el('div', { class: 'actions' }, submit('Сохранить')));
  ctx.submitForm(form, async data => {
    const body = Object.fromEntries(data);
    body.hours = Number(body.hours);
    body.depositPaid = data.has('depositPaid');
    body.tags = [...new Set(body.tags.split(',').map(value => value.trim()).filter(Boolean))];
    body.version = args.version ?? null;
    const saved = await api('/orders' + (order ? '/' + order.id : ''), { method: order ? 'PUT' : 'POST', body });
    ctx.notify('Заказ сохранён');
    await ctx.reload();
    await details(ctx, saved.id, clients);
  });
  ctx.modal(order ? 'Редактировать заказ' : 'Новый заказ', form);
}

async function details(ctx, id, clients) {
  const [order, notes] = await Promise.all([api('/orders/' + id), api('/orders/' + id + '/notes')]);
  const { editable, admin, run, reload, modal, close, notify } = ctx;
  const status = badges(labels.status[order.status], order.status);
  const info = el('div', { class: 'stack' },
    el('div', { class: 'inline' }, el('span', { class: 'muted' }, order.code), status, order.archived && badges('Архив')),
    el('div', { class: 'fields' },
      'Клиент · ' + order.client, 'Тип · ' + labels.type[order.type], 'Дата · ' + date(order.recordingDate),
      'Длительность · ' + order.hours + ' ч', 'Стоимость · ' + rubles.format(order.price),
      'Приоритет · ' + labels.priority[order.priority], order.depositPaid ? 'Предоплата внесена' : 'Предоплаты нет'),
    el('p', { class: 'break' }, order.description),
    order.tags.length > 0 && el('div', { class: 'inline' }, order.tags.map(tag => badges(tag))),
    el('small', {}, 'Создан: ' + time(order.createdAt) + ' · Изменён: ' + time(order.updatedAt)));
  const controls = el('div', { class: 'actions' },
    editable && !order.archived && action('Изменить', () => orderDialog(ctx, clients, order), 'primary'),
    editable && action(order.archived ? 'Восстановить' : 'Архивировать', run(async () => {
      if (!order.archived && !confirm('Архивировать заказ ' + order.code + '?')) return;
      await api('/orders/' + id + (order.archived ? '/restore' : ''), { method: order.archived ? 'POST' : 'DELETE' });
      await reload();
      await details(ctx, id, clients);
      notify(order.archived ? 'Заказ восстановлен' : 'Заказ архивирован');
    })),
    admin && order.archived && action('Удалить окончательно', run(async () => {
      if (!confirm('Удалить заказ ' + order.code + ' окончательно?')) return;
      await api('/orders/' + id + '/permanent', { method: 'DELETE' });
      close();
      await reload();
      notify('Заказ удалён');
    }), 'danger'));
  const noteList = notes.map(note => el('article', { class: 'card stack' },
    el('small', {}, note.author + ' · ' + time(note.createdAt) + (note.pinned ? ' · Закреплена' : '')),
    el('p', { class: 'break' }, note.body),
    editable && el('div', { class: 'actions' }, action('Изменить заметку', () => noteDialog(ctx, id, clients, note)),
      action('Удалить заметку', run(async () => {
        if (!confirm('Удалить заметку?')) return;
        await api('/orders/' + id + '/notes/' + note.id, { method: 'DELETE' });
        await details(ctx, id, clients);
      }), 'danger'))));
  modal(order.title, el('div', { class: 'stack' }, info, controls, el('h3', {}, 'Заметки'),
    notes.length ? noteList : el('p', { class: 'muted' }, 'Заметок пока нет'),
    editable && action('Добавить заметку', () => noteDialog(ctx, id, clients))));
}

function noteDialog(ctx, id, clients, note) {
  const form = el('form', { class: 'stack' },
    field('Текст', el('textarea', { name: 'body', required: true, maxlength: 2000 }, note?.body || '')),
    field('Закрепить заметку', checkbox('pinned', note?.pinned), 'check'),
    el('div', { class: 'actions' }, submit('Сохранить'), action('Назад к заказу', ctx.run(() => details(ctx, id, clients)))));
  ctx.submitForm(form, async data => {
    await api('/orders/' + id + '/notes' + (note ? '/' + note.id : ''), {
      method: note ? 'PUT' : 'POST', body: { body: data.get('body'), pinned: data.has('pinned') }
    });
    await details(ctx, id, clients);
  });
  ctx.modal(note ? 'Изменить заметку' : 'Новая заметка', form);
}

function bulkDialog(ctx) {
  const mode = select('action', {
    ARCHIVE: 'Архивировать', RESTORE: 'Восстановить', STATUS: 'Изменить статус', ADD_TAG: 'Добавить тег', REMOVE_TAG: 'Удалить тег'
  });
  const status = field('Статус', select('status', labels.status));
  const tag = field('Тег', textInput('tag', '', { maxlength: 32, required: true }));
  function showFields() {
    status.hidden = mode.value !== 'STATUS';
    tag.hidden = !['ADD_TAG', 'REMOVE_TAG'].includes(mode.value);
    tag.querySelector('input').disabled = tag.hidden;
  }
  mode.addEventListener('change', showFields);
  showFields();
  const form = el('form', { class: 'stack' }, el('p', {}, 'Выбрано заказов: ' + selected.size),
    field('Действие', mode), status, tag, el('div', { class: 'actions' }, submit('Выполнить')));
  ctx.submitForm(form, async data => {
    const result = await api('/orders/bulk', { method: 'POST', body: {
      ids: [...selected], action: data.get('action'), status: status.hidden ? null : data.get('status'), tag: data.get('tag')
    } });
    selected = new Set(result.errors.map(error => error.id));
    await ctx.reload();
    ctx.modal('Результат массовой операции', el('div', { class: 'stack' },
      el('p', {}, 'Выполнено: ' + result.successful.length + ' · Ошибок: ' + result.errors.length),
      result.errors.length > 0 && el('ul', {}, result.errors.map(error => el('li', {}, error.id + ' — ' + error.message)))));
  });
  ctx.modal('Массовая операция', form);
}

function importDialog(ctx) {
  const file = el('input', { type: 'file', name: 'file', accept: '.csv,text/csv', required: true });
  const result = el('div', { class: 'stack', 'aria-live': 'polite' });
  const mode = select('mode', { CREATE_ONLY: 'Только новые заказы', UPSERT: 'Создавать и обновлять по коду' });
  const form = el('form', { class: 'stack' }, field('Файл CSV', file), field('Режим', mode),
    el('div', { class: 'actions' }, submit('Проверить файл')), result);
  const clear = () => result.replaceChildren();
  file.addEventListener('change', clear);
  mode.addEventListener('change', clear);
  ctx.submitForm(form, async data => {
    clear();
    const checkedFile = file.files[0];
    const checkedMode = data.get('mode');
    const preview = await api('/orders/import/preview?mode=' + checkedMode, { method: 'POST', body: data });
    if (file.files[0] !== checkedFile || mode.value !== checkedMode) return;
    result.append(el('p', {}, 'Корректных: ' + preview.valid + ' · С ошибками: ' + preview.invalid));
    if (preview.errors.length) result.append(rowErrors(preview.errors));
    if (preview.valid) {
      const apply = action('Применить импорт', ctx.run(async () => {
        apply.disabled = true;
        const body = new FormData();
        body.set('file', checkedFile);
        try {
          const value = await api('/orders/import/apply?previewId=' + preview.previewId, { method: 'POST', body });
          result.replaceChildren(el('p', {}, 'Создано: ' + value.created + ' · Обновлено: ' + value.updated + ' · Пропущено: ' + value.skipped));
          if (value.errors.length) result.append(rowErrors(value.errors));
          await ctx.reload();
        } catch (error) {
          apply.disabled = false;
          throw error;
        }
      }), 'primary');
      result.append(el('div', { class: 'actions' }, apply));
    }
  });
  ctx.modal('Импорт заказов', form);
}

function rowErrors(errors) {
  return el('ul', {}, errors.map(error => el('li', {}, 'Строка ' + error.row + ' · ' + error.message)));
}
