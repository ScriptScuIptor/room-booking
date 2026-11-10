// «Демо гонки»: 10 одновременных HTTP-запросов на один и тот же слот.
(function () {
    const REQUESTS = 10;
    const $ = (id) => document.getElementById(id);

    // Сообщение вверху страницы — в том же месте и стиле, что и на остальных страницах
    function showMessage(type, text) {
        const box = $('messages');
        box.innerHTML = '';
        const div = document.createElement('div');
        div.className = 'alert ' + type;
        const icon = {success: '✓', error: '!', info: 'i'}[type];
        div.innerHTML = '<span class="alert-icon"></span><span class="alert-text"></span>' +
            '<button type="button" class="alert-close" aria-label="Закрыть">×</button>';
        div.querySelector('.alert-icon').textContent = icon;
        div.querySelector('.alert-text').textContent = text;
        div.querySelector('.alert-close').addEventListener('click', () => div.remove());
        box.appendChild(div);
    }

    function params() {
        return {
            roomId: Number($('raceRoom').value),
            roomName: $('raceRoom').selectedOptions[0].textContent,
            start: $('raceDate').value + 'T' + $('raceTime').value,
            durationMinutes: Number($('raceDuration').value),
            useLock: !$('raceUnsafe').checked
        };
    }

    function query(p) {
        return 'roomId=' + p.roomId + '&start=' + encodeURIComponent(p.start) + '&durationMinutes=' + p.durationMinutes;
    }

    async function clearSlot(p) {
        const resp = await fetch('/api/race/clear?' + query(p), {method: 'POST'});
        return resp.ok ? Number(await resp.text()) : 0;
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
        if (!$('raceDate').value) {
            showMessage('error', 'Укажите дату.');
            return;
        }
        const users = window.RACE_USERS;
        const btn = $('raceRun');
        btn.disabled = true;
        btn.textContent = 'Отправка…';

        try {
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
        } catch (e) {
            showMessage('error', 'Не удалось выполнить демо: ' + e.message);
        } finally {
            btn.disabled = false;
            btn.textContent = 'Отправить 10 запросов';
        }
    }

    function render(p, responses, slot) {
        const ok = responses.filter(r => r.ok).length;
        $('raceResult').hidden = false;
        $('raceMode').textContent = p.useLock ? 'С блокировкой' : 'Без блокировки';
        $('raceMode').className = 'mode ' + (p.useLock ? 'safe' : 'unsafe');
        $('okCount').textContent = ok;
        $('failCount').textContent = responses.length - ok;
        $('dbCount').textContent = slot.length;
        $('dbCount').parentElement.classList.toggle('bad', slot.length > 1);

        if (slot.length > 1) {
            showMessage('error', 'Двойная бронь: в базе ' + slot.length + ' пересекающихся броней комнаты «' +
                p.roomName + '» на один слот (' + slot.map(b => b.user).join(', ') + ').');
        } else if (slot.length === 1) {
            showMessage('success', 'Корректно: из ' + responses.length + ' запросов прошёл ровно один, в базе одна бронь (' +
                slot[0].user + '), остальные получили отказ.');
        } else {
            const reason = responses.find(r => !r.ok);
            showMessage('error', 'Ни один запрос не прошёл' + (reason ? ': ' + reason.message : '.'));
        }

        const list = $('raceResponses');
        list.innerHTML = '';
        responses.forEach(function (r) {
            const li = document.createElement('li');
            li.className = r.ok ? 'ok' : 'fail';
            const status = document.createElement('span');
            status.className = 'resp-status';
            status.textContent = r.ok ? 'успех' : 'отказ';
            const text = document.createElement('span');
            text.className = 'resp-text';
            text.textContent = r.user + ': ' + r.message;
            const time = document.createElement('span');
            time.className = 'resp-time';
            time.textContent = r.elapsedMs + ' мс';
            li.append(status, text, time);
            list.appendChild(li);
        });
    }

    $('raceUnsafe').addEventListener('change', function () {
        $('raceModeHint').textContent = this.checked
            ? 'Включено: проверка без блокировки, возможны двойные брони'
            : 'Выключено: защищённый режим с SELECT … FOR UPDATE';
    });

    $('raceRun').addEventListener('click', run);
    $('raceClear').addEventListener('click', async function () {
        const p = params();
        const removed = await clearSlot(p);
        $('raceResult').hidden = true;
        showMessage('info', 'Слот очищен: удалено броней — ' + removed + '.');
    });
})();
