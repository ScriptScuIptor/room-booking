// «Демо гонки»: 10 одновременных HTTP-запросов на один и тот же слот.
(function () {
    const REQUESTS = 10;
    const $ = (id) => document.getElementById(id);

    function params() {
        return {
            roomId: Number($('raceRoom').value),
            start: $('raceDate').value + 'T' + $('raceTime').value,
            durationMinutes: Number($('raceDuration').value),
            useLock: !$('raceUnsafe').checked
        };
    }

    function query(p) {
        return 'roomId=' + p.roomId + '&start=' + encodeURIComponent(p.start) + '&durationMinutes=' + p.durationMinutes;
    }

    async function clearSlot(p) {
        await fetch('/api/race/clear?' + query(p), {method: 'POST'});
    }

    async function sendOne(p, user, responses) {
        const body = JSON.stringify({
            roomId: p.roomId, start: p.start, durationMinutes: p.durationMinutes,
            userId: user.id, useLock: p.useLock
        });
        let result;
        try {
            const resp = await fetch('/api/race/book', {
                method: 'POST', headers: {'Content-Type': 'application/json'}, body: body
            });
            result = await resp.json();
            if (typeof result.ok !== 'boolean') {
                result = {ok: false, message: 'HTTP ' + resp.status, elapsedMs: 0};
            }
        } catch (e) {
            result = {ok: false, message: 'Сетевая ошибка: ' + e.message, elapsedMs: 0};
        }
        result.user = user.name;
        responses.push(result); // порядок push = порядок завершения запросов
        return result;
    }

    async function run() {
        const p = params();
        if (!p.start || p.start.length < 16) {
            alert('Укажите дату и время.');
            return;
        }
        const users = window.RACE_USERS;
        const btn = $('raceRun');
        btn.disabled = true;
        btn.textContent = 'Отправка…';

        // Перед каждым запуском очищаем слот, чтобы опыт был чистым
        await clearSlot(p);

        // Все 10 fetch() запускаются сразу, не дожидаясь друг друга; Promise.all ждёт все ответы.
        const responses = [];
        const all = [];
        for (let i = 0; i < REQUESTS; i++) {
            all.push(sendOne(p, users[i % users.length], responses));
        }
        await Promise.all(all);

        const slot = await (await fetch('/api/race/slot?' + query(p))).json();
        render(p, responses, slot);

        btn.disabled = false;
        btn.textContent = 'Запустить 10 запросов';
    }

    function render(p, responses, slot) {
        const ok = responses.filter(r => r.ok).length;
        $('raceResult').hidden = false;
        $('raceMode').textContent = p.useLock
            ? 'Режим: С БЛОКИРОВКОЙ (SELECT … FOR UPDATE)'
            : 'Режим: БЕЗ БЛОКИРОВКИ (небезопасно)';
        $('raceMode').className = 'mode ' + (p.useLock ? 'safe' : 'unsafe');
        $('okCount').textContent = ok;
        $('failCount').textContent = responses.length - ok;
        $('dbCount').textContent = slot.length;

        const verdict = $('raceVerdict');
        if (slot.length > 1) {
            verdict.className = 'alert error';
            verdict.textContent = 'ДВОЙНАЯ БРОНЬ! В базе ' + slot.length + ' пересекающихся броней на один слот: ' +
                slot.map(b => b.user + ' (id ' + b.id + ')').join(', ') + '.';
        } else if (slot.length === 1) {
            verdict.className = 'alert success';
            verdict.textContent = 'Корректно: в базе ровно одна бронь — ' + slot[0].user + ' (id ' + slot[0].id + ').';
        } else {
            verdict.className = 'alert info';
            verdict.textContent = 'Ни один запрос не прошёл — проверьте, что слот не в прошлом.';
        }

        const list = $('raceResponses');
        list.innerHTML = '';
        responses.forEach(function (r) {
            const li = document.createElement('li');
            li.className = r.ok ? 'ok' : 'fail';
            li.textContent = (r.ok ? '✔ ' : '✘ ') + r.user + ': ' + r.message + ' — ' + r.elapsedMs + ' мс';
            list.appendChild(li);
        });
    }

    $('raceRun').addEventListener('click', run);
    $('raceClear').addEventListener('click', async function () {
        await clearSlot(params());
        $('raceResult').hidden = true;
        alert('Слот очищен.');
    });
})();
