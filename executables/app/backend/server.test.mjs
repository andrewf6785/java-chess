import test from 'node:test';
import assert from 'node:assert/strict';
import { once } from 'node:events';
import { WebSocket } from 'ws';
import { createRelay } from './server.mjs';

async function setup(t, options) {
    const relay = createRelay(options);
    relay.server.listen(0, '127.0.0.1');
    await once(relay.server, 'listening');
    t.after(() => relay.close());
    return `ws://127.0.0.1:${relay.server.address().port}/play`;
}

async function player(url, options) {
    const socket = new WebSocket(url, options);
    const messages = [];
    const readers = [];
    socket.on('message', data => {
        const message = data.toString();
        if (readers.length) readers.shift()(message);
        else messages.push(message);
    });
    await once(socket, 'open');
    return {
        socket,
        send: text => socket.send(text),
        read: () => messages.length ? Promise.resolve(messages.shift()) :
            Promise.race([
                new Promise(resolve => readers.push(resolve)),
                new Promise((_, reject) => {
                    const timer = setTimeout(() => reject(new Error('message timeout')), 2000);
                    timer.unref();
                })
            ])
    };
}

async function pair(url) {
    const white = await player(url);
    assert.equal(await white.read(), 'WAIT');
    const black = await player(url);
    assert.equal(await white.read(), 'START WHITE');
    assert.equal(await black.read(), 'START BLACK');
    return { white, black };
}

test('matchmaking assigns colors and isolates simultaneous games', async t => {
    const url = await setup(t);
    const first = await pair(url);
    const second = await pair(url);
    first.white.send('MOVE 0 e2 e4 -');
    assert.equal(await first.white.read(), 'OK 0');
    assert.equal(await first.black.read(), 'MOVE 0 e2 e4 -');
    second.white.send('MOVE 0 d2 d4 -');
    assert.equal(await second.white.read(), 'OK 0');
    assert.equal(await second.black.read(), 'MOVE 0 d2 d4 -');
    first.black.send('MOVE 1 e7 e5 -');
    assert.equal(await first.black.read(), 'OK 1');
    assert.equal(await first.white.read(), 'MOVE 1 e7 e5 -');
});

test('relay rejects malformed, binary, duplicate and out-of-turn moves', async t => {
    const url = await setup(t);
    const { white, black } = await pair(url);
    black.send('MOVE 0 e7 e5 -');
    assert.match(await black.read(), /^ERROR /);
    white.send('MOVE 0 z2 e4 -');
    assert.match(await white.read(), /^ERROR /);
    white.send('MOVE 0 e2 e4 dragon');
    assert.match(await white.read(), /^ERROR /);
    white.socket.send(Buffer.from('MOVE 0 e2 e4 -'));
    assert.match(await white.read(), /^ERROR /);
    white.send('MOVE 0 e2 e4 -');
    assert.equal(await white.read(), 'OK 0');
    assert.equal(await black.read(), 'MOVE 0 e2 e4 -');
    white.send('MOVE 0 e2 e4 -');
    assert.match(await white.read(), /^ERROR /);
});

test('promotion choices travel with the complete move', async t => {
    const url = await setup(t);
    const { white, black } = await pair(url);
    white.send('MOVE 0 b7 a8 knight');
    assert.equal(await white.read(), 'OK 0');
    assert.equal(await black.read(), 'MOVE 0 b7 a8 knight');
});

test('resignation ends both clients once and rejects later moves', async t => {
    const url = await setup(t);
    const { white, black } = await pair(url);
    black.send('RESIGN');
    assert.equal(await white.read(), 'END WHITE resigned 0');
    assert.equal(await black.read(), 'END WHITE resigned 0');
    white.send('MOVE 0 e2 e4 -');
    assert.equal(await white.read(), 'ERROR No active game');
});

test('abrupt disconnect awards the remaining opponent the game', async t => {
    const url = await setup(t);
    const { white, black } = await pair(url);
    white.socket.terminate();
    assert.equal(await black.read(), 'END BLACK disconnected 0');
});

test('a disconnected waiting player is removed from matchmaking', async t => {
    const url = await setup(t);
    const abandoned = await player(url);
    assert.equal(await abandoned.read(), 'WAIT');
    abandoned.socket.close();
    await once(abandoned.socket, 'close');
    await pair(url);
});

test('waiting players can cancel matchmaking', async t => {
    const url = await setup(t);
    const waiting = await player(url);
    assert.equal(await waiting.read(), 'WAIT');
    waiting.send('RESIGN');
    assert.equal(await waiting.read(), 'END NONE cancelled 0');
    await pair(url);
});

test('the last accepted move precedes the ending on the receiving client', async t => {
    const url = await setup(t);
    const { white, black } = await pair(url);
    white.send('MOVE 0 e2 e4 -');
    assert.equal(await white.read(), 'OK 0');
    white.send('RESIGN');
    assert.equal(await black.read(), 'MOVE 0 e2 e4 -');
    assert.equal(await black.read(), 'END BLACK resigned 1');
    assert.equal(await white.read(), 'END BLACK resigned 1');
});

test('checkmate and stalemate completion are relayed without a false disconnect', async t => {
    const url = await setup(t);
    const { white, black } = await pair(url);
    white.send('MOVE 0 h5 f7 -');
    assert.equal(await white.read(), 'OK 0');
    assert.equal(await black.read(), 'MOVE 0 h5 f7 -');
    white.send('FINISH CHECKMATE');
    assert.equal(await white.read(), 'END WHITE checkmate 1');
    assert.equal(await black.read(), 'END WHITE checkmate 1');
    white.socket.close();
    const other = await pair(url);
    other.white.send('FINISH STALEMATE');
    assert.equal(await other.white.read(), 'END NONE stalemate 0');
    assert.equal(await other.black.read(), 'END NONE stalemate 0');
});

test('heartbeat detects a connection that no longer responds', async t => {
    const url = await setup(t, { heartbeatMs: 50 });
    const white = await player(url, { autoPong: false });
    assert.equal(await white.read(), 'WAIT');
    const black = await player(url);
    assert.equal(await white.read(), 'START WHITE');
    assert.equal(await black.read(), 'START BLACK');
    assert.equal(await black.read(), 'END BLACK disconnected 0');
});

test('a board disagreement ends both clients without a winner', async t => {
    const url = await setup(t);
    const { white, black } = await pair(url);
    const relayClientClose = once(white.socket, 'close');
    white.send('DESYNC');
    assert.equal(await white.read(), 'END NONE desync 0');
    assert.equal(await black.read(), 'END NONE desync 0');
    white.socket.close();
    await relayClientClose;
});

test('server shutdown tells both clients the game was interrupted', async t => {
    const relay = createRelay();
    relay.server.listen(0, '127.0.0.1');
    await once(relay.server, 'listening');
    t.after(() => relay.close());
    const { white, black } = await pair(`ws://127.0.0.1:${relay.server.address().port}/play`);
    const closing = relay.close();
    assert.equal(await white.read(), 'END NONE server_shutdown 0');
    assert.equal(await black.read(), 'END NONE server_shutdown 0');
    await closing;
});
