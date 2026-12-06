export function el(tag, attrs = {}, ...children) {
  const node = document.createElement(tag);
  for (const [key, value] of Object.entries(attrs)) {
    if (key.startsWith('on')) node.addEventListener(key.slice(2), value);
    else if (typeof value === 'boolean') node.toggleAttribute(key, value);
    else if (value !== undefined && value !== null && value !== false) node.setAttribute(key, value);
  }
  node.append(...children.flat().filter(value => value !== undefined && value !== null && value !== false));
  return node;
}

export function field(label, control, className) {
  return el('label', { class: className }, label, control);
}

export function textInput(name, value = '', options = {}) {
  return el('input', { name, value, ...options });
}

export function select(name, data, value, attrs = {}) {
  const values = Array.isArray(data) ? data : Object.entries(data);
  const control = el('select', { name, ...attrs }, values.map(([key, label]) => el('option', { value: key }, label)));
  control.value = value ?? values[0]?.[0] ?? '';
  return control;
}

export function checkbox(name, value, attrs = {}) {
  return el('input', { type: 'checkbox', name, checked: Boolean(value), ...attrs });
}

export function action(label, onclick, className, attrs = {}) {
  return el('button', { type: 'button', class: className, onclick, ...attrs }, label);
}

export function submit(label) {
  return el('button', { type: 'submit', class: 'primary' }, label);
}

export function badges(label, state) {
  return el('span', { class: 'status', 'data-state': state }, label);
}

export function table(headers, rows, empty = 'Записей пока нет') {
  return el('div', { class: 'table-wrap panel' }, el('table', {},
    el('thead', {}, el('tr', {}, headers.map(value => el('th', {}, value)))),
    el('tbody', {}, rows.length ? rows.map(row => el('tr', {}, row.map(cell => el('td', {}, cell))))
      : el('tr', {}, el('td', { colspan: headers.length, class: 'muted' }, empty)))));
}

export function pager(result, change) {
  return el('div', { class: 'pagination' },
    el('span', { class: 'muted' }, 'Всего: ' + result.total + ' · Страница ' + (result.page + 1) + ' из ' + Math.max(1, result.pages)),
    el('div', { class: 'actions' },
      action('Назад', () => change(result.page - 1), '', { disabled: result.page === 0 }),
      action('Далее', () => change(result.page + 1), '', { disabled: result.page + 1 >= result.pages })));
}

export const labels = {
  status: { CREATED: 'Создан', CONFIRMED: 'Подтверждён', IN_PROGRESS: 'В работе', COMPLETED: 'Завершён', CANCELLED: 'Отменён' },
  type: { SINGLE: 'Сингл', ALBUM: 'Альбом', JINGLE: 'Джингл', VOICEOVER: 'Озвучка', MIXING: 'Сведение' },
  priority: { LOW: 'Низкий', MEDIUM: 'Средний', HIGH: 'Высокий' },
  priceBand: { LOW: 'До 10 000 ₽', MEDIUM: '10 000–19 999 ₽', HIGH: 'От 20 000 ₽' },
  clientRole: { SOLO_ARTIST: 'Сольный исполнитель', BAND: 'Группа', PRODUCER: 'Продюсер', LABEL: 'Лейбл' },
  roles: { VIEWER: 'Просмотр', EDITOR: 'Редактор', ADMIN: 'Администратор' }
};

export function query(data) {
  return new URLSearchParams(Object.entries(data).filter(([, value]) => value !== '' && value != null)).toString();
}

export const rubles = new Intl.NumberFormat('ru-RU', { style: 'currency', currency: 'RUB', maximumFractionDigits: 0 });
export function date(value) {
  return value ? value.slice(0, 10).split('-').reverse().join('.') : '—';
}
export function time(value) {
  return value ? new Date(value).toLocaleString('ru-RU') : '—';
}
