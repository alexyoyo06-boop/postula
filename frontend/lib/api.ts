/**
 * Cliente del navegador. Todas las llamadas van a /api/b/... (route handler de Next),
 * que añade el token desde una cookie httpOnly y reenvía a la API de Spring.
 * El JWT nunca está disponible para JavaScript del navegador.
 */

export class ApiError extends Error {
  constructor(
    public status: number,
    message: string,
    public fieldErrors: Record<string, string> = {},
    /** Cuerpo completo del error (p. ej. existingId en un 409 de duplicado). */
    public body: Record<string, unknown> = {},
  ) {
    super(message);
  }
}

async function parseError(res: Response): Promise<ApiError> {
  let message = `Error ${res.status}`;
  let fields: Record<string, string> = {};
  let body: Record<string, unknown> = {};
  try {
    body = await res.json();
    message = (body.detail as string) ?? (body.title as string) ?? message;
    fields = (body.errors as Record<string, string>) ?? {};
  } catch {
    // respuesta sin cuerpo JSON
  }
  return new ApiError(res.status, message, fields, body);
}

export async function api<T>(path: string, init: RequestInit = {}): Promise<T> {
  const headers = new Headers(init.headers);
  if (init.body && !(init.body instanceof FormData) && !headers.has("Content-Type")) {
    headers.set("Content-Type", "application/json");
  }
  const res = await fetch(`/api/b/${path.replace(/^\//, "")}`, { ...init, headers });
  if (res.status === 401) {
    if (typeof window !== "undefined" && !window.location.pathname.startsWith("/login")) {
      // fuera de React (sin router): recarga completa a /login, que además limpia la caché
      // eslint-disable-next-line @next/next/no-location-assign-relative-destination
      window.location.href = "/login";
    }
    throw await parseError(res);
  }
  if (!res.ok) throw await parseError(res);
  if (res.status === 204) return undefined as T;
  return res.json() as Promise<T>;
}

export const fetcher = <T>(path: string) => api<T>(path);

export function post<T>(path: string, body: unknown): Promise<T> {
  return api<T>(path, { method: "POST", body: JSON.stringify(body) });
}

export function put<T>(path: string, body: unknown): Promise<T> {
  return api<T>(path, { method: "PUT", body: JSON.stringify(body) });
}

export function del(path: string): Promise<void> {
  return api<void>(path, { method: "DELETE" });
}
