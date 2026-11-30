import http from 'node:http';
import { pathToFileURL } from 'node:url';
import { WebSocket, WebSocketServer } from 'ws';

export function createRelay({ heartbeatMs = 10000 } = {}) {
    const server = http.createServer((request, response) => {
        response.writeHead(request.url === '/health' || request.url === '/' ? 200 : 404,
            { 'Content-Type': 'application/json' });
        response.end(JSON.stringify({ service: 'hwx-chess-relay', ok: true }));
    });
    const sockets = new WebSocketServer({ server, path: '/play', maxPayload: 256, perMessageDeflate: false });
    const waiting = [];
    const games = new Set();
    let closing = false;

    function send(player, text) {
        if (player.socket.readyState === WebSocket.OPEN) player.socket.send(text);
    }

    function finish(game, winner, reason) {
        if (game.finished) return;
        game.finished = true;
        games.delete(game);
        const message = `END ${winner} ${reason} ${game.ply}`;
        send(game.white, message);
        send(game.black, message);
    }

    function leave(player, reason) {
        const index = waiting.indexOf(player);
        if (index !== -1) waiting.splice(index, 1);
        if (player.game) {
            finish(player.game, player.color === 'WHITE' ? 'BLACK' : 'WHITE', reason);
        } else {
            send(player, 'END NONE cancelled 0');
        }
    }

    sockets.on('connection', socket => {
        if (closing) {
            socket.close(1012, 'Server shutting down');
            return;
        }
        const player = { socket, color: null, game: null, alive: true };
        socket.player = player;
        while (waiting.length && waiting[0].socket.readyState !== WebSocket.OPEN) waiting.shift();
        const opponent = waiting.shift();
        if (opponent) {
            const game = { white: opponent, black: player, turn: 'WHITE', ply: 0, finished: false };
            opponent.color = 'WHITE';
            player.color = 'BLACK';
            opponent.game = player.game = game;
            games.add(game);
            send(opponent, 'START WHITE');
            send(player, 'START BLACK');
        } else {
            waiting.push(player);
            send(player, 'WAIT');
        }

        socket.on('pong', () => { player.alive = true; });
        socket.on('close', () => leave(player, 'disconnected'));
        socket.on('error', () => {
            leave(player, 'disconnected');
            socket.terminate();
        });
        socket.on('message', (data, binary) => {
            const text = data.toString();
            if (!binary && text === 'RESIGN') {
                leave(player, 'resigned');
                return;
            }
            const game = player.game;
            if (!game || game.finished) {
                send(player, 'ERROR No active game');
                return;
            }
            if (!binary && text === 'DESYNC') {
                finish(game, 'NONE', 'desync');
                return;
            }
            if (!binary && (text === 'FINISH CHECKMATE' || text === 'FINISH STALEMATE')) {
                finish(game, text === 'FINISH STALEMATE' ? 'NONE' :
                    (game.turn === 'WHITE' ? 'BLACK' : 'WHITE'),
                    text === 'FINISH STALEMATE' ? 'stalemate' : 'checkmate');
                return;
            }
            const move = !binary && /^MOVE (\d+) ([a-h][1-8]) ([a-h][1-8]) (-|queen|rook|bishop|knight)$/.exec(text);
            if (!move || Number(move[1]) !== game.ply || player.color !== game.turn) {
                send(player, 'ERROR Invalid move or wrong turn');
                return;
            }
            // The Java clients check chess legality; the relay checks turn and move order.
            game.ply++;
            game.turn = game.turn === 'WHITE' ? 'BLACK' : 'WHITE';
            send(player, `OK ${move[1]}`);
            send(player.color === 'WHITE' ? game.black : game.white, text);
        });
    });

    const heartbeat = setInterval(() => {
        for (const socket of sockets.clients) {
            if (!socket.player.alive) {
                leave(socket.player, 'disconnected');
                socket.terminate();
            } else {
                socket.player.alive = false;
                socket.ping();
            }
        }
    }, heartbeatMs);
    heartbeat.unref();

    let closed;
    function close() {
        if (closed) return closed;
        closed = shutdown();
        return closed;
    }

    async function shutdown() {
        closing = true;
        clearInterval(heartbeat);
        for (const game of games) finish(game, 'NONE', 'server_shutdown');
        for (const player of waiting) send(player, 'END NONE server_shutdown 0');
        waiting.length = 0;
        for (const socket of sockets.clients) socket.close(1001, 'Server shutting down');
        const timeout = setTimeout(() => {
            for (const socket of sockets.clients) socket.terminate();
        }, 1000);
        timeout.unref();
        await new Promise(resolve => server.close(resolve));
        await new Promise(resolve => sockets.close(resolve));
        clearTimeout(timeout);
    }

    return { server, close };
}

if (process.argv[1] && import.meta.url === pathToFileURL(process.argv[1]).href) {
    const relay = createRelay();
    relay.server.listen(Number(process.env.PORT || 10000), '0.0.0.0', () => {
        console.log(`Chess relay listening on port ${relay.server.address().port}`);
    });
    process.on('SIGTERM', () => relay.close().then(() => process.exit(0)));
    process.on('SIGINT', () => relay.close().then(() => process.exit(0)));
}
