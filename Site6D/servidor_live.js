'use strict';

// Servidor local do Portal 6º D com live-reload controlado.
// Uso: node servidor_live.js [raiz] [porta]

const crypto = require('crypto');
const fs = require('fs');
const http = require('http');
const path = require('path');

const ROOT = path.resolve(process.argv[2] || __dirname);
const PORT = Number(process.argv[3]) || Number(process.env.PORT) || 8977;
const HOST = '127.0.0.1';
const QUIET_PERIOD_MS = 900;
const MIN_RELOAD_INTERVAL_MS = 600;
const POLL_INTERVAL_MS = 1500;
const SECURITY_HEADERS = {
    'X-Frame-Options': 'DENY',
    'X-Content-Type-Options': 'nosniff',
    'Referrer-Policy': 'strict-origin-when-cross-origin',
    'Permissions-Policy': 'camera=(), microphone=(), geolocation=()',
    'Content-Security-Policy': "default-src 'self'; img-src 'self' data: blob:; style-src 'self' 'unsafe-inline'; script-src 'self' 'unsafe-inline'; connect-src 'self'; frame-ancestors 'none'; base-uri 'self'; form-action 'self'"
};

const MIME = {
    '.html': 'text/html; charset=utf-8',
    '.json': 'application/json; charset=utf-8',
    '.js': 'application/javascript; charset=utf-8',
    '.css': 'text/css; charset=utf-8',
    '.txt': 'text/plain; charset=utf-8',
    '.md': 'text/plain; charset=utf-8',
    '.png': 'image/png',
    '.jpg': 'image/jpeg',
    '.jpeg': 'image/jpeg',
    '.webp': 'image/webp',
    '.svg': 'image/svg+xml',
    '.ico': 'image/x-icon'
};

const LIVE_CLIENT = `<script data-live-reload>(function () {
    if (window.__portalLiveReload) return;
    window.__portalLiveReload = true;
    const source = new EventSource('/__lr/sse');
    source.addEventListener('reload', () => {
        source.close();
        window.location.reload();
    });
}());</script>`;

const clients = new Set();
let pendingReloadTimer = null;
let lastReloadAt = 0;
let fileSnapshot = new Map();

function isAllowedFile(filePath) {
    const relative = path.relative(ROOT, path.resolve(filePath));
    if (!relative || relative.startsWith('..') || path.isAbsolute(relative)) return false;

    const parts = relative.split(path.sep);
    const topLevel = parts[0].toLowerCase();
    if (topLevel === 'backup_20260905_2254' || topLevel.startsWith('backup_')) return false;
    if (topLevel === 'dados') return true;
    if (parts.length !== 1) return false;

    return ['index.html', 'gsap.min.js', '_headers'].includes(parts[0].toLowerCase());
}

function hashFile(filePath) {
    try {
        const contents = fs.readFileSync(filePath);
        return crypto.createHash('sha1').update(contents).digest('hex');
    } catch {
        return null;
    }
}

function collectSnapshot() {
    const snapshot = new Map();

    function visit(directory) {
        let entries;
        try {
            entries = fs.readdirSync(directory, { withFileTypes: true });
        } catch {
            return;
        }

        for (const entry of entries) {
            const filePath = path.join(directory, entry.name);
            if (entry.isDirectory()) {
                if (path.relative(ROOT, filePath).split(path.sep)[0].toLowerCase() === 'dados') {
                    visit(filePath);
                }
                continue;
            }
            if (isAllowedFile(filePath)) {
                const hash = hashFile(filePath);
                if (hash) snapshot.set(path.resolve(filePath), hash);
            }
        }
    }

    visit(ROOT);
    return snapshot;
}

function snapshotsDiffer(previous, current) {
    if (previous.size !== current.size) return true;
    for (const [filePath, hash] of current) {
        if (previous.get(filePath) !== hash) return true;
    }
    return false;
}

function broadcastReload() {
    const payload = 'event: reload\ndata: reload\n\n';
    console.log(`[live] conteúdo alterado -> ${clients.size} aba(s) recarregando`);
    for (const response of clients) {
        try {
            response.write(payload);
        } catch {
            clients.delete(response);
        }
    }
}

function scheduleReload() {
    if (pendingReloadTimer) clearTimeout(pendingReloadTimer);
    pendingReloadTimer = setTimeout(() => {
        pendingReloadTimer = null;
        const elapsed = Date.now() - lastReloadAt;
        const wait = Math.max(0, MIN_RELOAD_INTERVAL_MS - elapsed);
        if (wait > 0) {
            pendingReloadTimer = setTimeout(() => {
                pendingReloadTimer = null;
                lastReloadAt = Date.now();
                broadcastReload();
            }, wait);
            return;
        }
        lastReloadAt = Date.now();
        broadcastReload();
    }, QUIET_PERIOD_MS);
}

function handlePossibleChange(filePath) {
    if (!isAllowedFile(filePath)) return;
    const nextSnapshot = collectSnapshot();
    if (snapshotsDiffer(fileSnapshot, nextSnapshot)) {
        fileSnapshot = nextSnapshot;
        scheduleReload();
    }
}

function startWatchers() {
    fileSnapshot = collectSnapshot();
    try {
        const watcher = fs.watch(ROOT, { recursive: true }, (_event, name) => {
            if (!name) return;
            handlePossibleChange(path.resolve(ROOT, String(name)));
        });
        watcher.on('error', error => {
            console.error('[live] watcher encerrado:', error.message);
        });
    } catch (error) {
        console.error('[live] fs.watch recursivo indisponível:', error.message);
    }

    setInterval(() => {
        const nextSnapshot = collectSnapshot();
        if (snapshotsDiffer(fileSnapshot, nextSnapshot)) {
            fileSnapshot = nextSnapshot;
            scheduleReload();
        }
    }, POLL_INTERVAL_MS);
}

function safePathFromRequest(requestPath) {
    let pathname;
    try {
        pathname = decodeURIComponent(requestPath);
    } catch {
        return null;
    }
    if (pathname === '/') pathname = '/index.html';
    const fullPath = path.resolve(ROOT, `.${pathname}`);
    const relative = path.relative(ROOT, fullPath);
    if (relative.startsWith('..') || path.isAbsolute(relative)) return null;
    return fullPath;
}

const server = http.createServer((request, response) => {
    const requestPath = (request.url || '/').split('?')[0];

    if (requestPath === '/__lr/sse') {
        response.writeHead(200, {
            ...SECURITY_HEADERS,
            'Content-Type': 'text/event-stream; charset=utf-8',
            'Cache-Control': 'no-store',
            Connection: 'keep-alive'
        });
        response.write('retry: 1000\nevent: connected\ndata: connected\n\n');
        clients.add(response);
        const heartbeat = setInterval(() => {
            try {
                response.write(': keep-alive\n\n');
            } catch {
                clearInterval(heartbeat);
                clients.delete(response);
            }
        }, 15000);
        request.on('close', () => {
            clearInterval(heartbeat);
            clients.delete(response);
        });
        return;
    }

    const fullPath = safePathFromRequest(requestPath);
    if (!fullPath) {
        response.writeHead(403);
        response.end('Forbidden');
        return;
    }

    fs.stat(fullPath, (error, stats) => {
        if (error || !stats.isFile()) {
            response.writeHead(404);
            response.end('Not Found');
            return;
        }

        const extension = path.extname(fullPath).toLowerCase();
        if (extension === '.html') {
            fs.readFile(fullPath, (readError, contents) => {
                if (readError) {
                    response.writeHead(500);
                    response.end('Erro lendo arquivo');
                    return;
                }
                const marker = Buffer.from('</body>');
                const position = contents.indexOf(marker);
                const body = position === -1
                    ? Buffer.concat([contents, Buffer.from(LIVE_CLIENT)])
                    : Buffer.concat([contents.slice(0, position), Buffer.from(LIVE_CLIENT), contents.slice(position)]);
                response.writeHead(200, {
                    ...SECURITY_HEADERS,
                    'Content-Type': MIME[extension],
                    'Cache-Control': 'no-cache'
                });
                response.end(body);
            });
            return;
        }

        response.writeHead(200, {
            ...SECURITY_HEADERS,
            'Content-Type': MIME[extension] || 'application/octet-stream',
            'Cache-Control': 'no-store'
        });
        fs.createReadStream(fullPath).pipe(response);
    });
});

startWatchers();
server.on('error', error => {
    if (error.code === 'EADDRINUSE') {
        console.error(`[live] a porta ${PORT} já está em uso; escolha outra porta ou encerre o processo anterior.`);
    } else {
        console.error(`[live] falha ao iniciar o servidor: ${error.message}`);
    }
    process.exit(1);
});
server.listen(PORT, HOST, () => {
    console.log(`[live] http://${HOST}:${PORT}`);
    console.log(`[live] raiz: ${ROOT}`);
    console.log('[live] watcher: index.html, gsap.min.js, _headers e dados/**');
});
