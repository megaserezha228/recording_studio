'use strict';
const $ = id => document.getElementById(id);
const esc = value => String(value ?? '').replace(/[&<>"']/g, c => ({ '&': '&amp;', '<': '&lt;', '>': '&gt;', '"': '&quot;', "'": '&#39;' }[c]));
const labels = {
    CREATED: 'Создан', CONFIRMED: 'Подтверждён', IN_PROGRESS: 'В работе', COMPLETED: 'Завершён', CANCELLED: 'Отменён',
    SINGLE: 'Сингл', ALBUM: 'Альбом', JINGLE: 'Джингл', VOICEOVER: 'Озвучка', MIXING: 'Сведение',
    LOW: 'Низкий', MEDIUM: 'Средний', HIGH: 'Высокий', SHORT: 'Короткая', STANDARD: 'Стандартная', LONG: 'Длинная',
    ADMIN: 'Администратор', EDITOR: 'Редактор', VIEWER: 'Просмотр', SOLO_ARTIST: 'Исполнитель', BAND: 'Группа',
    PRODUCER: 'Продюсер', LABEL: 'Лейбл', true: 'Да', false: 'Нет', NEW: 'Только новые', UPSERT: 'Обновлять по коду',
    ARCHIVE: 'Удалить в архив', PERMANENT: 'Удалить окончательно', RESTORE: 'Восстановить', STATUS: 'Изменить статус', ADD_TAG: 'Добавить тег', REMOVE_TAG: 'Снять тег',
    asc: 'По возрастанию', desc: 'По убыванию', time: 'Время', actor: 'Пользователь', event: 'Событие', EQ: '=', GT: '>', GE: '≥', LT: '<', LE: '≤',
    code: 'Код', title: 'Название', hours: 'Часы', price: 'Стоимость', recordingDate: 'Дата записи'
};
const statuses = ['CREATED', 'CONFIRMED', 'IN_PROGRESS', 'COMPLETED', 'CANCELLED'];
const roles = ['VIEWER', 'EDITOR', 'ADMIN'];
let session = null, clients = [], tab = 'orders', page = 0, pageSize = 10, filter = { archived: 'false', sort: 'recordingDate', direction: 'desc' };
let auditFilter = { q: '', sort: 'time', direction: 'desc' };
const names = { orders: 'Заказы', clients: 'Клиенты', analytics: 'Аналитика', users: 'Пользователи', audit: 'Аудит' };
const editor = () => session.user.role !== 'VIEWER';
const admin = () => session.user.role === 'ADMIN';
const params = obj => new URLSearchParams(Object.entries(obj).filter(([, v]) => v !== '' && v != null)).toString();
const translated = value => labels[value] ?? value;
const button = (label, action, primary = false) => `<button type="button" data-act="${action}" class="${primary ? 'primary' : ''}">${esc(label)}</button>`;
const field = (label, key, value = '', type = 'text', extra = '') => `<label>${esc(label)}<input name="${key}" type="${type}" value="${esc(value)}" ${extra}></label>`;
const select = (label, key, values, current, any = false) => `<label>${esc(label)}<select name="${key}">${any ? '<option value="">Все</option>' : ''}${values.map(v => {
    const [key, text] = Array.isArray(v) ? v : [v, translated(v)];
    return `<option value="${esc(key)}" ${String(key) === String(current) ? 'selected' : ''}>${esc(text)}</option>`;
}).join('')}</select></label>`;
const form = (id, html, submit, cls = '') => `<form id="${id}" class="${cls}">${html}<button type="submit">${submit}</button></form>`;
const table = (headers, rows) => `<div class="table-wrap"><table><thead><tr>${headers.map(h => `<th>${h}</th>`).join('')}</tr></thead><tbody>${rows.map(r => `<tr>${r.map(c => `<td>${c}</td>`).join('')}</tr>`).join('')}</tbody></table>${rows.length ? '' : '<p>Записей нет</p>'}</div>`;
const notice = message => { $('notice').textContent = message; };
const close = () => { if ($('dialog').open)
    $('dialog').close(); };
function modal(html) { $('panel').innerHTML = html; if (!$('dialog').open)
    $('dialog').showModal(); }
function bind(id, fn) {
    $(id).onsubmit = run(async (e) => { e.preventDefault(); await fn(Object.fromEntries(new FormData(e.currentTarget))); });
}
function run(fn) {
    return async (e) => {
        try {
            await fn(e);
        }
        catch (error) {
            notice(error.message);
            if ($('dialog').open) {
                let msg = $('panel').querySelector('[role=alert]');
                if (!msg) {
                    msg = document.createElement('p');
                    msg.setAttribute('role', 'alert');
                    $('panel').prepend(msg);
                }
                msg.textContent = error.message;
            }
        }
    };
}
async function request(path, method = 'GET', body, asText = false, retry = true) {
    const headers = {};
    const publicAuth = ['/auth/login', '/auth/refresh', '/auth/logout'].includes(path);
    if (session && !publicAuth)
        headers.Authorization = 'Bearer ' + session.accessToken;
    if (body && !(body instanceof FormData)) {
        headers['Content-Type'] = 'application/json';
        body = JSON.stringify(body);
    }
    const response = await fetch('/api' + path, { method, headers, body });
    if (response.status === 401 && session && retry && !publicAuth) {
        const old = session;
        try {
            session = await request('/auth/refresh', 'POST', { refreshToken: old.refreshToken }, false, false);
        }
        catch (e) {
            login();
            throw e;
        }
        return request(path, method, body && headers['Content-Type'] ? JSON.parse(body) : body, asText, false);
    }
    const data = await response.text();
    if (!response.ok) {
        let message = response.statusText;
        try {
            message = JSON.parse(data).message;
        }
        catch { }
        throw Error(message);
    }
    return asText ? data : data ? JSON.parse(data) : null;
}
function login() {
    close();
    session = null;
    filter = { archived: 'false', sort: 'recordingDate', direction: 'desc' };
    pageSize = 10;
    userRows = [];
    clients = [];
    $('panel').replaceChildren();
    $('nav').innerHTML = '';
    $('account').textContent = '';
    $('view').innerHTML = '<h1 class="auth">Вход в студию</h1>' + form('login', field('Электронная почта', 'email', '', 'email', 'required autocomplete="username"') +
        field('Пароль', 'password', '', 'password', 'required autocomplete="current-password"'), 'Войти', 'compact');
    bind('login', async (data) => {
        session = await request('/auth/login', 'POST', data);
        notice('');
        page = 0;
        tab = 'orders';
        if (session.user.temporary)
            password();
        else
            await render();
    });
}
function password() {
    $('view').innerHTML = '<h1 class="auth">Смена пароля</h1>' + form('password', field('Текущий пароль', 'currentPassword', '', 'password', 'required') +
        field('Новый пароль (от 12 символов, буквы и цифры)', 'newPassword', '', 'password', 'required minlength="12"'), 'Сохранить', 'compact');
    bind('password', async (data) => { await request('/auth/password', 'POST', data); login(); notice('Пароль изменён. Войдите с новым паролем.'); });
}
function nav() {
    const keys = admin() ? Object.keys(names) : ['orders', 'clients', 'analytics'];
    $('nav').innerHTML = keys.map(k => `<button data-act="tab-${k}" aria-current="${k === tab}">${names[k]}</button>`).join('') +
        (admin() ? '<a href="/swagger-ui.html" target="_blank" rel="noopener">Swagger</a>' : '') + button('Пароль', 'password') + button('Выход', 'logout');
    $('account').textContent = session.user.name + ' · ' + translated(session.user.role);
}
function pager(total) {
    return `<div class="pager"><button data-act="previous" ${page === 0 ? 'disabled' : ''}>Назад</button>
    <span>${page + 1} / ${Math.max(1, Math.ceil(total / pageSize))} · всего ${total}</span>
    <button data-act="next" ${(page + 1) * pageSize >= total ? 'disabled' : ''}>Далее</button></div>`;
}
const clientOptions = (includeInactive = true, current = null) => clients.filter(c => includeInactive || c.active || c.id === current).map(c => [c.id, c.full_name]);
async function render() {
    close();
    nav();
    if (tab === 'orders' || tab === 'clients')
        clients = await request('/clients');
    if (tab === 'orders')
        return orders();
    if (tab === 'clients')
        return clientList();
    if (tab === 'analytics')
        return analytics();
    return administration();
}
const date = value => value.split('-').reverse().join('.');
const money = value => value.toLocaleString('ru-RU') + ' ₽';
const badge = status => '<span class="badge ' + esc(status) + '">' + esc(translated(status)) + '</span>';
const facts = pairs => '<dl>' + pairs.map(([key, value]) => '<dt>' + key + '</dt><dd>' + esc(value) + '</dd>').join('') + '</dl>';
function splitView(content, title, hint) {
    return '<div class="split">' + content + '<aside><h3>' + title + '</h3><div id="details"><p>' + hint + '</p></div></aside></div>';
}
function attachRows(items, details) {
    const rows = document.querySelectorAll('.split tbody tr');
    rows.forEach((row, i) => {
        row.onclick = e => {
            if (e.target.closest('input')) return;
            rows.forEach(other => other.classList.remove('selected'));
            row.classList.add('selected');
            $('details').innerHTML = details(items[i]);
            if (tab === 'orders') addOrderActions($('details'), items[i]);
        };
        row.ondblclick = e => {
            if (!e.target.closest('input,button')) row.querySelector('button')?.click();
        };
    });
}
async function orders() {
    const list = await request('/orders?' + params({ ...filter, page, size: pageSize }));
    if (page > 0 && page >= list.totalPages) {
        page = Math.max(0, list.totalPages - 1);
        return orders();
    }
    const f = filter;
    const filters = field('Поиск', 'q', f.q, 'search', 'placeholder="Название, описание, код или клиент"') +
        select('Статус', 'status', statuses, f.status, true) +
        select('Клиент', 'clientId', clientOptions(), f.clientId, true) +
        select('Оплачен', 'paid', [true, false], f.paid, true) +
        select('Длительность', 'workload', ['SHORT', 'STANDARD', 'LONG'], f.workload, true) +
        field('Тег', 'tag', f.tag) + select('Архив', 'archived', [true, false], f.archived, true) +
        select('Сравнение часов', 'op', ['EQ', 'LT', 'LE', 'GT', 'GE'], f.op) +
        field('Часы', 'hours', f.hours, 'number', 'min="0"') +
        select('Сортировка', 'sort', ['recordingDate', 'title', 'code', 'hours', 'price'], f.sort) +
        select('Направление', 'direction', ['asc', 'desc'], f.direction) +
        select('На странице', 'size', [5, 10, 25, 50, 100], pageSize) + button('Сбросить', 'clear');
    const selectable = editor();
    const rows = list.content.map(o => [
        ...(selectable ? [`<input type="checkbox" aria-label="Выбрать ${esc(o.code)}" name="selected" value="${o.id}" data-version="${o.version}" data-archived="${o.archived}">`] : []),
        button(o.title, 'order-' + o.id), esc(clients.find(c => c.id === o.clientId)?.full_name),
        translated(o.type), date(o.recordingDate), o.hours, money(o.price), translated(o.priority), badge(o.status)
    ]);
    const columns = [...(selectable ? ['Выбор'] : []), 'Название', 'Клиент', 'Тип', 'Дата записи', 'Часы', 'Стоимость', 'Приоритет', 'Статус'];
    $('view').innerHTML = '<div class="tools">' +
        (selectable ? button('Добавить', 'new-order', true) + button('Действие с выбранными', 'bulk') : '') +
        button('Обновить', 'refresh') + button('Статистика', 'tab-analytics') +
        (selectable ? button('Импорт CSV', 'import') : '') + button('Экспорт CSV', 'export') + '</div>' +
        form('filters', filters, 'Применить') + splitView(table(columns, rows), 'Карточка заказа', 'Выберите заказ в таблице, чтобы увидеть подробности.') +
        pager(list.totalElements);
    attachRows(list.content, o => {
        const client = clients.find(c => c.id === o.clientId);
        return '<h2>' + esc(o.title) + '</h2>' + badge(o.status) + '<p>' + esc(o.description) + '</p>' +
            facts([['Код', o.code], ['Клиент', client?.full_name], ['Телефон', client?.phone],
                ['Тип записи', translated(o.type)], ['Приоритет', translated(o.priority)], ['Дата записи', date(o.recordingDate)],
                ['Часы', o.hours], ['Стоимость', money(o.price)], ['Оплата', translated(o.paid)],
                ['Теги', o.tags.join(', ') || 'Нет'], ['Архив', translated(o.archived)]]) +
            button('Карточка и заметки', 'order-' + o.id, true) + (editor() ? button('Изменить', 'edit-' + o.id) : '');
    });
    bind('filters', async (data) => { pageSize = Number(data.size); delete data.size; filter = data; page = 0; await orders(); });
}
function addOrderActions(container, order) {
    if (!editor() || !order.id) return;
    const actions = order.archived ? ['RESTORE'] : ['ARCHIVE'];
    if (order.archived && admin()) actions.push('PERMANENT');
    for (const action of actions) {
        const control = document.createElement('button');
        control.type = 'button';
        control.textContent = labels[action];
        if (action !== 'RESTORE') control.className = 'danger';
        control.onclick = run(async () => {
            if (action === 'ARCHIVE' && !confirm('Удалить заказ «' + order.title + '»? Его можно будет восстановить из архива.')) return;
            if (action === 'PERMANENT' && !confirm('Окончательно удалить заказ «' + order.title + '» вместе с заметками? Это действие нельзя отменить.')) return;
            control.disabled = true;
            try {
                const suffix = action === 'RESTORE' ? '/restore' : action === 'PERMANENT' ? '/permanent' : '';
                await request('/orders/' + order.id + suffix + '?version=' + order.version, action === 'RESTORE' ? 'POST' : 'DELETE');
                await render();
                notice(action === 'RESTORE' ? 'Заказ восстановлен.' : action === 'ARCHIVE' ? 'Заказ перемещён в архив.' : 'Заказ удалён окончательно.');
            } finally {
                control.disabled = false;
            }
        });
        container.append(control);
    }
}
async function orderCard(id) {
    const o = await request('/orders/' + id);
    const notes = await request('/orders/' + id + '/notes');
    const rows = [['Клиент', clients.find(c => c.id === o.clientId)?.full_name], ['Дата', date(o.recordingDate)], ['Статус', translated(o.status)],
        ['Тип', translated(o.type)], ['Приоритет', translated(o.priority)], ['Часы', o.hours], ['Стоимость, ₽', o.price], ['Оплата', translated(o.paid)],
        ['Длительность', translated(o.workload)], ['Теги', o.tags.join(', ')], ['Архив', translated(o.archived)], ['Версия', o.version]];
    modal(`<h2>${esc(o.code)} · ${esc(o.title)}</h2><article><p>${esc(o.description)}</p></article>` + table(['Поле', 'Значение'], rows.map(r => r.map(esc))) +
        '<div id="cardActions">' + (editor() ? button('Изменить', 'editorder') : '') + '</div>' + '<h2>Заметки</h2>' +
        (editor() ? button('Добавить заметку', 'addnote') : '') + notes.map(n => `<article class="card"><strong>${n.pinned ? 'Закреплено · ' : ''}${esc(n.author)}</strong> · ${esc(new Date(n.created_at).toLocaleString('ru-RU'))}<p>${esc(n.body)}</p>${editor() ? button('Изменить', 'note-' + n.id) + button('Удалить', 'delnote-' + n.id) : ''}</article>`).join(''));
    addOrderActions($('cardActions'), o);
    $('panel').onclick = run(async (e) => {
        const a = e.target.closest('button')?.dataset.act;
        if (!a)
            return;
        if (a === 'editorder')
            return orderForm(o);
        if (a === 'addnote' || a.startsWith('note-')) {
            const n = notes.find(n => 'note-' + n.id === a);
            modal(form('note', `<label>Текст заметки<textarea name="body" maxlength="2000" required>${esc(n?.body)}</textarea></label>` +
                select('Закрепить', 'pinned', [false, true], n?.pinned), 'Сохранить'));
            bind('note', async (data) => { await request('/orders/' + id + '/notes' + (n ? '/' + n.id : ''), n ? 'PUT' : 'POST', { ...data, pinned: data.pinned === 'true' }); await orderCard(id); });
        }
        if (a.startsWith('delnote-') && confirm('Удалить заметку?')) {
            await request('/orders/' + id + '/notes/' + a.slice(8), 'DELETE');
            await orderCard(id);
        }
    });
}
function orderForm(o = {}) {
    modal('<h2>' + (o.id ? 'Изменение заказа' : 'Новый заказ') + '</h2>' + form('orderform', field('Код', 'code', o.code, 'text', 'required maxlength="60" pattern="[A-Za-z0-9_\\-]+"') +
        field('Название', 'title', o.title, 'text', 'required maxlength="200"') +
        `<label>Описание<textarea name="description" maxlength="4000" required>${esc(o.description)}</textarea></label>` +
        select('Клиент', 'clientId', clientOptions(false, o.clientId), o.clientId) +
        (admin() ? '<button type="button" id="addClient">Добавить клиента</button>' : '') +
        select('Статус', 'status', statuses, o.status) +
        select('Тип', 'type', ['SINGLE', 'ALBUM', 'JINGLE', 'VOICEOVER', 'MIXING'], o.type) + select('Приоритет', 'priority', ['LOW', 'MEDIUM', 'HIGH'], o.priority) +
        field('Дата записи', 'recordingDate', o.recordingDate, 'date', 'required') + field('Часы', 'hours', o.hours ?? 1, 'number', 'required min="1" max="12"') +
        select('Оплачен', 'paid', [false, true], o.paid) + field('Теги через запятую', 'tags', o.tags?.join(', ')), 'Сохранить'));
    addOrderActions($('orderform'), o);
    if (admin()) $('addClient').onclick = () => clientForm({}, $('orderform'));
    bind('orderform', async (d) => {
        if (!d.clientId) throw Error('Выберите клиента');
        await request('/orders' + (o.id ? '/' + o.id : ''), o.id ? 'PUT' : 'POST', { ...d, hours: +d.hours, clientId: +d.clientId, paid: d.paid === 'true', tags: d.tags.split(',').map(t => t.trim()).filter(Boolean), version: o.version });
        await render();
    });
}
function clientList() {
    const rows = clients.map(c => [c.id, button(c.full_name, 'showclient-' + c.id), translated(c.role),
        esc(c.email), esc(c.phone), translated(c.active)]);
    $('view').innerHTML = '<div class="tools"><h1>Клиенты студии</h1><span>Всего: ' + clients.length + '</span>' +
        (admin() ? button('Добавить клиента', 'new-client', true) : '') + button('Обновить', 'refresh') + '</div>' +
        splitView(table(['№', 'ФИО / название', 'Роль', 'Email', 'Телефон', 'Активен'], rows),
            'Карточка клиента', 'Выберите клиента в таблице, чтобы увидеть его данные и заказы.');
    attachRows(clients, c => '<h2>' + esc(c.full_name) + '</h2>' + badge(c.role) +
        facts([['Email', c.email], ['Телефон', c.phone], ['Активен', translated(c.active)]]) +
        (admin() ? button('Изменить клиента', 'client-' + c.id) + button('Удалить клиента', 'delclient-' + c.id) : '') +
        '<h3>Заказы клиента</h3><div id="clientOrders">Загрузка…</div>' + button('Все заказы', 'byclient-' + c.id));
    document.querySelectorAll('.split tbody tr').forEach((row, i) => {
        row.addEventListener('click', run(async () => {
            const target = $('clientOrders');
            const result = await request('/orders?clientId=' + clients[i].id + '&archived=false&size=5&sort=recordingDate&direction=desc');
            target.innerHTML = '<p>Активных заказов: ' + result.totalElements + '</p>' +
                result.content.map(o => button(o.title + ' · ' + date(o.recordingDate), 'order-' + o.id)).join('');
        }));
    });
}
function clientForm(c = {}, order = null) {
    const fields = field('Имя или название', 'fullName', c.full_name, 'text', 'required maxlength="100"') +
        field('Почта', 'email', c.email, 'email', 'required maxlength="100"') +
        field('Телефон', 'phone', c.phone, 'tel', 'required maxlength="20"') +
        select('Роль', 'role', ['SOLO_ARTIST', 'BAND', 'PRODUCER', 'LABEL'], c.role) +
        (order ? '' : select('Активен', 'active', [true, false], c.active));
    const html = '<h2>Карточка клиента</h2>' + form('clientform', fields, 'Сохранить');
    const previous = [...$('panel').childNodes];
    function returnToOrder() {
        $('panel').replaceChildren(...previous);
        $('dialog').oncancel = null;
        $('close').onclick = close;
        $('close').textContent = 'Закрыть';
        order.elements.clientId.focus();
    }
    modal(html);
    if (order) {
        $('close').textContent = 'Вернуться к заказу';
        $('close').onclick = returnToOrder;
        $('dialog').oncancel = event => {
            event.preventDefault();
            returnToOrder();
        };
    }
    bind('clientform', async data => {
        const active = order ? true : data.active === 'true';
        const id = await request('/clients' + (c.id ? '/' + c.id : ''), c.id ? 'PUT' : 'POST', { ...data, active });
        if (!order) return render();
        clients.push({ ...data, id, full_name: data.fullName, active });
        order.elements.clientId.add(new Option(data.fullName, id, true, true));
        returnToOrder();
    });
}
async function analytics() {
    const data = await request('/analytics/summary');
    const metrics = [['Всего заказов', data.total], ['Активные', data.active], ['В архиве', data.archived], ['Оплачены', data.paid], ['Среднее число часов', data.average_hours]];
    $('view').innerHTML = '<div class="tools"><h1>Статистика студии</h1>' + button('Обновить', 'refresh') + '</div><div class="grid">' + metrics.map(([label, value]) => `<div class="card">${label}<strong class="metric">${esc(value)}</strong></div>`).join('') + '</div><div class="grid">' +
        [['Клиенты', data.clients], ['Статусы', data.statuses], ['Длительность', data.workloads]].map(([name, rows]) => '<section><h2>' + name + '</h2>' + table(['Группа', 'Заказы'], rows.map(r => [esc(translated(r.label)), r.count])) + '</section>').join('') + '</div>';
}
let userRows = [];
async function administration() {
    const isUsers = tab === 'users';
    const data = await request('/admin/' + tab + '?' + params({ page, size: pageSize, ...(isUsers ? {} : auditFilter) }));
    if (isUsers)
        userRows = data.content;
    $('view').innerHTML = '<div class="tools"><h1>' + names[tab] + '</h1>' +
        (isUsers ? button('Добавить пользователя', 'new-user', true) : '') + button('Обновить', 'refresh') + '</div>' + (isUsers ?
        table(['Имя', 'Логин', 'Доступ', 'Активен', 'Пароль'], userRows.map(u => [button(u.name, 'user-' + u.id), esc(u.email), translated(u.role), translated(u.active), button('Сбросить', 'reset-' + u.id)])) :
        form('auditfilter', field('Поиск', 'q', auditFilter.q) + select('Сортировка', 'sort', ['time', 'event', 'actor'], auditFilter.sort) +
            select('Направление', 'direction', ['desc', 'asc'], auditFilter.direction), 'Найти') +
            table(['Время', 'Пользователь', 'Событие', 'Объект', 'UUID', 'Описание', 'ID запроса'], data.content.map(e => [new Date(e.occurred_at).toLocaleString('ru-RU'), e.actor, e.event, e.entity, e.entity_id, e.description, e.correlation_id].map(esc)))) + pager(data.totalElements);
    if (!isUsers)
        bind('auditfilter', async (d) => { auditFilter = d; page = 0; await administration(); });
}
function temporaryPassword() {
    const bytes = crypto.getRandomValues(new Uint8Array(16));
    return 'Rs9-' + Array.from(bytes, b => b.toString(16).padStart(2, '0')).join('');
}
function userForm(u = {}, reset = false) {
    const credential = () => field('Временный пароль для передачи пользователю', 'temporaryPassword', temporaryPassword(), 'text', 'required minlength="12" autocomplete="off"');
    const fields = reset ? credential() : field('Имя', 'name', u.name, 'text', 'required') + field('Логин', 'email', u.email, 'email', 'required') +
        select('Уровень доступа', 'role', roles, u.role) + select('Активен', 'active', [true, false], u.active) + (u.id ? '' : credential());
    modal('<h2>' + (reset ? 'Сброс пароля' : 'Учётная запись') + '</h2>' + form('userform', fields, 'Сохранить'));
    bind('userform', async (d) => {
        await request('/admin/users' + (u.id ? '/' + u.id : '') + (reset ? '/reset-password' : ''), u.id && !reset ? 'PUT' : 'POST', reset ? d : { ...d, active: d.active === 'true' });
        if (u.id === session.user.id) {
            login();
            notice('Учётная запись изменена. Войдите повторно.');
            return;
        }
        await render();
    });
}
async function removeArchived(selected) {
    const result = { success: [], errors: [] };
    for (const item of selected) {
        try {
            await request('/orders/' + item.value + '/permanent?version=' + item.dataset.version, 'DELETE');
            result.success.push(item.value);
        } catch (error) {
            result.errors.push({ id: item.value, message: error.message });
        }
    }
    return result;
}
function bulk() {
    const selected = Array.from(document.querySelectorAll('[name=selected]:checked'));
    const ids = selected.map(c => c.value);
    if (!ids.length) throw Error('Выберите заказы в таблице');
    const operations = ['STATUS', 'ADD_TAG', 'REMOVE_TAG'];
    if (selected.some(c => c.dataset.archived === 'false')) operations.unshift('ARCHIVE');
    if (selected.some(c => c.dataset.archived === 'true')) operations.unshift('RESTORE');
    if (admin() && selected.every(c => c.dataset.archived === 'true')) operations.push('PERMANENT');
    modal('<h2>Выбрано заказов: ' + ids.length + '</h2>' + form('bulkform', select('Операция', 'operation', operations) +
        select('Новый статус', 'status', statuses) + field('Тег', 'tag'), 'Применить'));
    const fields = $('bulkform').elements;
    const submit = $('bulkform').querySelector('[type=submit]');
    fields.operation.onchange = () => {
        const operation = fields.operation.value;
        fields.status.parentElement.hidden = operation !== 'STATUS';
        fields.tag.parentElement.hidden = !operation.endsWith('_TAG');
        submit.textContent = ['ARCHIVE', 'PERMANENT'].includes(operation) ? labels[operation] : 'Применить';
    };
    fields.operation.onchange();
    bind('bulkform', async (d) => {
        if (submit.disabled) return;
        const targets = selected.filter(c => {
            if (d.operation === 'ARCHIVE') return c.dataset.archived === 'false';
            if (d.operation === 'RESTORE') return c.dataset.archived === 'true';
            return true;
        });
        if (d.operation === 'ARCHIVE' && !confirm('Переместить в архив заказов: ' + targets.length + '?')) return;
        if (d.operation === 'PERMANENT' && !confirm('Удалить окончательно заказов: ' + targets.length + '? Восстановить их и заметки будет невозможно.')) return;
        submit.disabled = true;
        try {
            const result = d.operation === 'PERMANENT'
                ? await removeArchived(targets)
                : await request('/orders/bulk', 'POST', { ...d, ids: targets.map(c => c.value) });
            await render();
            notice('Выполнено: ' + result.success.length + '. Ошибок: ' + result.errors.length +
                result.errors.map(e => '\n' + e.id + ' · ' + e.message).join(''));
        } finally {
            submit.disabled = false;
        }
    });
}
async function download() {
    const csv = await request('/orders/export?' + params(filter), 'GET', undefined, true);
    const url = URL.createObjectURL(new Blob([csv], { type: 'text/csv;charset=utf-8' }));
    const link = document.createElement('a');
    link.href = url;
    link.download = 'orders.csv';
    link.click();
    setTimeout(() => URL.revokeObjectURL(url), 1000);
}
function importForm() {
    modal('<h2>Импорт заказов</h2>' + form('upload', field('Файл CSV', 'file', '', 'file', 'accept=".csv" required') +
        select('Режим', 'mode', ['NEW', 'UPSERT']), 'Проверить'));
    bind('upload', async (d) => {
        const body = new FormData();
        body.append('file', d.file);
        const result = await request('/orders/import/preview?mode=' + d.mode, 'POST', body);
        modal('<h2>Результат проверки</h2><p>Корректных строк: ' + result.valid + '. Ошибок: ' + result.invalid + '</p>' +
            (result.errors.length ? table(['Строка', 'Ошибка'], result.errors.map(e => [e.row, esc(e.message)])) : '') +
            (result.previewId ? '<button id="apply" class="primary">Применить импорт</button>' : ''));
        if (result.previewId)
            $('apply').onclick = run(async () => {
                const r = await request('/orders/import/apply', 'POST', { previewId: result.previewId });
                await render();
                notice('Импортировано строк: ' + r.applied);
            });
    });
}
document.addEventListener('click', run(async (e) => {
    const a = e.target.closest('button')?.dataset.act;
    if (!a || $('dialog').open)
        return;
    notice('');
    $('panel').onclick = null;
    if (a.startsWith('tab-')) {
        tab = a.slice(4);
        page = 0;
        return render();
    }
    if (a === 'next' || a === 'previous') {
        page += a === 'next' ? 1 : -1;
        return render();
    }
    if (a === 'password')
        return password();
    if (a === 'logout') {
        try {
            await request('/auth/logout', 'POST', { refreshToken: session.refreshToken });
        }
        finally {
            login();
        }
        return;
    }
    if (a === 'refresh') return render();
    if (a === 'clear' || a.startsWith('byclient-')) {
        filter = { archived: 'false', sort: 'recordingDate', direction: 'desc' };
        if (a.startsWith('byclient-')) filter.clientId = a.slice(9);
        page = 0;
        pageSize = 10;
        tab = 'orders';
        return render();
    }
    if (a.startsWith('edit-')) return orderForm(await request('/orders/' + a.slice(5)));
    if (a === 'new-order')
        return orderForm();
    if (a.startsWith('order-'))
        return orderCard(a.slice(6));
    if (a === 'new-client')
        return clientForm();
    if (a.startsWith('delclient-')) {
        const client = clients.find(c => c.id === Number(a.slice(10)));
        if (!client || !confirm('Удалить клиента «' + client.full_name + '» из справочника?')) return;
        await request('/clients/' + client.id, 'DELETE');
        return render();
    }
    if (a.startsWith('client-'))
        return clientForm(clients.find(c => c.id === Number(a.slice(7))));
    if (a === 'new-user')
        return userForm();
    if (a.startsWith('user-') || a.startsWith('reset-'))
        return userForm(userRows.find(u => a.endsWith(u.id)), a.startsWith('reset-'));
    if (a === 'bulk')
        return bulk();
    if (a === 'export')
        return download();
    if (a === 'import')
        return importForm();
}));
$('close').onclick = close;
login();

