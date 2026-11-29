import { NextResponse, type NextRequest } from "next/server";

/**
 * Comprobación optimista: sin cookie de sesión → a /login.
 * La autorización de verdad la hace la API de Spring validando el JWT.
 */
export function proxy(request: NextRequest) {
  const hasSession = request.cookies.has("postula_token");
  const isLogin = request.nextUrl.pathname.startsWith("/login");

  if (!hasSession && !isLogin) {
    const login = new URL("/login", request.url);
    // volver a donde iba tras entrar (p. ej. /compartir desde el botón del navegador)
    if (request.nextUrl.pathname !== "/") {
      login.searchParams.set("next", request.nextUrl.pathname + request.nextUrl.search);
    }
    return NextResponse.redirect(login);
  }
  if (hasSession && isLogin) {
    return NextResponse.redirect(new URL("/", request.url));
  }
  return NextResponse.next();
}

export const config = {
  // todo menos la API interna, estáticos, iconos, manifest y service worker
  matcher: ["/((?!api|_next/static|_next/image|favicon.ico|icons|manifest.webmanifest|sw.js|offline).*)"],
};
