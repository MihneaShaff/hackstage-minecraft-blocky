# NEBUNIRU

Open `index.html?demo` in a browser (or `/?demo` when served from the root).
The demo starts signed in with 260 points. Reload to reset the five spins
and history. Select **Iesi** to preview the guest screen.

- `index.html` contains the responsive page and prize dialog.
- `app.css` styles the layout, lights and reduced-motion mode.
- `app.js` handles the API, SVG wheel and icons, sound and confetti.
- `assets/night.svg` and `assets/mascot.png` supply the local artwork.

Serve this folder at `/` with the same-origin `/api/*` routes. No build or
dependencies. Login links use `/#t=<URL-encoded token>`. The server sets
the HttpOnly session cookie. Keep the wheel order stable during a session.
The spin response uses a zero-based index into the clockwise segments array.
