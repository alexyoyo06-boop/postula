import { cookies } from "next/headers";
import { NextResponse } from "next/server";
import { API_URL, TOKEN_COOKIE } from "@/lib/server";

/**
 * Backend-for-frontend: /api/b/<ruta> → <API_URL>/api/<ruta>, añadiendo
 * "Authorization: Bearer <token>" a partir de la cookie httpOnly.
 */
async function forward(request: Request, ctx: RouteContext<"/api/b/[...path]">) {
  const { path } = await ctx.params;
  if (path.some((p) => p === ".." || p === ".")) {
    return NextResponse.json({ detail: "Ruta no válida" }, { status: 400 });
  }
  const token = (await cookies()).get(TOKEN_COOKIE)?.value;
  if (!token) {
    return NextResponse.json({ detail: "Sesión caducada" }, { status: 401 });
  }

  const search = new URL(request.url).search;
  const target = `${API_URL}/api/${path.map(encodeURIComponent).join("/")}${search}`;

  const headers = new Headers({ Authorization: `Bearer ${token}` });
  const contentType = request.headers.get("content-type");
  if (contentType) headers.set("Content-Type", contentType);
  headers.set("Accept", request.headers.get("accept") ?? "application/json");

  const hasBody = !["GET", "HEAD"].includes(request.method);
  const upstream = await fetch(target, {
    method: request.method,
    headers,
    body: hasBody ? await request.arrayBuffer() : undefined,
    cache: "no-store",
  }).catch(() => null);

  if (!upstream) {
    return NextResponse.json({ detail: "La API no responde" }, { status: 502 });
  }

  const out = new Headers();
  for (const h of ["content-type", "content-disposition"]) {
    const v = upstream.headers.get(h);
    if (v) out.set(h, v);
  }
  const response = new NextResponse(upstream.status === 204 ? null : upstream.body, {
    status: upstream.status,
    headers: out,
  });
  if (upstream.status === 401) {
    response.cookies.delete(TOKEN_COOKIE); // token caducado o inválido
  }
  return response;
}

export { forward as GET, forward as POST, forward as PUT, forward as DELETE };
