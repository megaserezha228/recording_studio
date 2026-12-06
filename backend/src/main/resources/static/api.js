let session;
let refreshRequest;

export class ApiError extends Error {
  constructor(response, body) {
    super(body?.message || 'Ошибка HTTP ' + response.status);
    this.status = response.status;
    this.correlationId = body?.correlationId || response.headers.get('X-Correlation-ID');
  }
}

async function send(path, options = {}, token) {
  const { method = 'GET', body } = options;
  const headers = new Headers();
  if (token) headers.set('Authorization', 'Bearer ' + token);
  if (body && !(body instanceof FormData)) headers.set('Content-Type', 'application/json');
  const response = await fetch('/api' + path, {
    method, headers, body: body instanceof FormData ? body : body && JSON.stringify(body)
  });
  if (!response.ok) {
    const error = await response.json().catch(() => undefined);
    throw new ApiError(response, error);
  }
  if (response.status === 204) return undefined;
  if (response.headers.get('Content-Type')?.includes('text/csv')) return response.blob();
  return response.json();
}

function remember(value) {
  session = value;
  return session.user;
}

export async function login(email, password) {
  return remember(await send('/auth/login', { method: 'POST', body: { email, password } }));
}

export async function logout() {
  const previous = session;
  await refreshRequest?.catch(() => undefined);
  const refreshToken = session?.refreshToken || previous?.refreshToken;
  try {
    if (refreshToken) await send('/auth/logout', { method: 'POST', body: { refreshToken } });
  } finally {
    session = undefined;
  }
}

export function forget() { session = undefined; }

export async function changePassword(currentPassword, newPassword) {
  return remember(await api('/auth/password', { method: 'POST', body: { currentPassword, newPassword } }));
}

export async function api(path, options) {
  const token = session?.accessToken;
  try {
    return await send(path, options, token);
  } catch (error) {
    if (error.status !== 401 || !session) throw error;
    if (session.accessToken === token) {
      refreshRequest ??= send('/auth/refresh', {
        method: 'POST', body: { refreshToken: session.refreshToken }
      }).then(remember).finally(() => { refreshRequest = undefined; });
      await refreshRequest;
    }
    return send(path, options, session?.accessToken);
  }
}
