import { cookies } from "next/headers";
import { NextResponse } from "next/server";
import { API_URL, TOKEN_COOKIE, cookieOptions } from "@/lib/server";

/**
 * POST /api/session  { mode: "login" | "register" | "demo", email, password, name }
 * Pide el token a la API y lo guarda en una cookie httpOnly. Al navegador solo le llega el usuario.
 */
export async function POST(request: Request) {
  const body = await request.json().catch(() => ({}));
  const mode = body.mode === "register" ? "register" : "login";

  const credentials =
    body.mode === "demo"
      ? { email: "demo@postula.dev", password: "postula-demo" }
      : { email: body.email, password: body.password, name: body.name };

  const res = await fetch(`${API_URL}/api/auth/${mode}`, {
    method: "POST",
    headers: { "Content-Type": "application/json" },
    body: JSON.stringify(credentials),
    cache: "no-store",
  }).catch(() => null);

  if (!res) {
    return NextResponse.json({ detail: "La API no responde. ¿Está arrancada?" }, { status: 502 });
  }
  const data = await res.json().catch(() => ({}));
  if (!res.ok) {
    return NextResponse.json(data, { status: res.status });
  }

  const jar = await cookies();
  jar.set(TOKEN_COOKIE, data.token, cookieOptions(new Date(data.expiresAt)));
  return NextResponse.json({ user: data.user });
}

/** DELETE /api/session → cerrar sesión. */
export async function DELETE() {
  const jar = await cookies();
  jar.delete(TOKEN_COOKIE);
  return new NextResponse(null, { status: 204 });
}
