"""Groq simulado: python servidor.py [carpeta]. GET /modo/<ok|error|limite|clave|lento|vacio> cambia la respuesta."""
import email, http.server, json, pathlib, sys, time

carpeta = pathlib.Path(sys.argv[1] if len(sys.argv) > 1 else '.')
modo = 'ok'

class Groq(http.server.BaseHTTPRequestHandler):
    def responder(self, codigo, cuerpo):
        datos = json.dumps(cuerpo).encode()
        self.send_response(codigo); self.send_header('Content-Type', 'application/json')
        self.send_header('Content-Length', str(len(datos))); self.end_headers(); self.wfile.write(datos)

    def do_GET(self):
        global modo
        if self.path.startswith('/modo/'): modo = self.path[6:]; return self.responder(200, modo)
        self.responder(401 if modo == 'clave' else 200, {'data': []})

    def do_POST(self):
        crudo = self.rfile.read(int(self.headers['Content-Length']))
        partes = email.message_from_bytes(b'Content-Type: ' + self.headers['Content-Type'].encode() + b'\r\n\r\n' + crudo).get_payload()
        campos = {p.get_param('name', header='content-disposition'): p.get_payload(decode=True) for p in partes}
        (carpeta / 'recibido.m4a').write_bytes(campos.pop('file'))
        print(modo, self.path, bool(self.headers['Authorization']), {k: v.decode() for k, v in campos.items()}, flush=True)
        if modo == 'lento': time.sleep(8)
        codigo = {'error': 500, 'limite': 429, 'clave': 401}.get(modo, 200)
        try: self.responder(codigo, {'text': '' if modo == 'vacio' else ' Mañana a las diez revisamos el proyecto, ¿sí?'})
        except OSError: print('cortado por la app', flush=True)

http.server.ThreadingHTTPServer(('127.0.0.1', 8098), Groq).serve_forever()
