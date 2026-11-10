// «Демо гонки»: два опыта по 10 одновременных HTTP-запросов на один и тот же слот.
(function () {
    const REQUESTS = 10;
    const REVEAL_STEP_MS = 140; // плашки окрашиваются по очереди, в порядке ответов сервера
    const reduceMotion = window.matchMedia('(prefers-reduced-motion: reduce)').matches;
    const $ = (id) => document.getElementById(id);
    const users = window.RACE_USERS;
    let running = false;

    function params() {
        return {
            roomId: Number($('raceRoom').value),
            roomName: $('raceRoom').selectedOptions[0].textContent,
            start: $('raceDate').value + 'T' + $('raceTime').value,
            durationMinutes: Number($('raceDuration').value)
        };
    }

    const query = (p) => 'roomId=' + p.roomId + '&start=' + encodeURIComponent(p.start) +
        '&durationMinutes=' + p.durationMinutes;

    const sleep = (ms) => new Promise((r) => setTimeout(r, ms));

    // 1 бронь, 2 брони, 5 броней
    function bookings(n) {
        const m10 = n % 10, m100 = n % 100;
        const word = m10 === 1 && m100 !== 11 ? 'бронь'
            : m10 >= 2 && m10 <= 4 && (m100 < 12 || m100 > 14) ? 'брони' : 'броней';
        return n + ' ' + word;
    }

    function resetColumn(col) {
        const list = col.querySelector('.chips');
        list.innerHTML = '';
        for (let i = 0; i < REQUESTS; i++) {
            const user = users[i % users.length];
            const li = document.createElement('li');
            li.className = 'chip';
            li.innerHTML = '<span class="chip-n"></span><span class="chip-user"></span><span class="chip-ms"></span>';
            li.querySelector('.chip-n').textContent = '№' + (i + 1);
            li.querySelector('.chip-user').textContent = user.name;
            list.appendChild(li);
        }
        col.classList.remove('done', 'doubled', 'correct');
        col.querySelector('.score-ok b').textContent = '0';
        col.querySelector('.score-fail b').textContent = '0';
        col.querySelector('.score-db').textContent = 'Отправляем запросы…';
    }

    async function sendOne(p, useLock, index) {
        const user = users[index % users.length];
        try {
            const resp = await fetch('/api/race/book', {
                method: 'POST',
                headers: {'Content-Type': 'application/json'},
                body: JSON.stringify({
                    roomId: p.roomId, start: p.start, durationMinutes: p.durationMinutes,
                    userId: user.id, useLock: useLock
                })
            });
            const r = await resp.json();
            return typeof r.ok === 'boolean' ? r : {ok: false, message: 'HTTP ' + resp.status, elapsedMs: 0};
        } catch (e) {
            return {ok: false, message: 'Сервер не ответил', elapsedMs: 0};
        }
    }

    async function runColumn(col) {
        const p = params();
        const useLock = col.dataset.useLock === 'true';
        if (!$('raceDate').value) {
            Toast.show('error', 'Укажите дату опыта.');
            return;
        }
        resetColumn(col);
        col.classList.add('running');
        const chips = col.querySelectorAll('.chip');

        await fetch('/api/race/clear?' + query(p), {method: 'POST'});

        // Все 10 fetch() стартуют сразу. finished — порядок, в котором сервер отвечал.
        const finished = [];
        await Promise.all(Array.from({length: REQUESTS}, (_, i) =>
            sendOne(p, useLock, i).then((r) => finished.push({index: i, result: r}))));

        // Окрашиваем плашки по одной в порядке ответов — так видно, что ответы пришли не одновременно
        for (let k = 0; k < finished.length; k++) {
            const {index, result} = finished[k];
            const chip = chips[index];
            chip.classList.add(result.ok ? 'ok' : 'fail');
            chip.querySelector('.chip-ms').textContent = result.elapsedMs + ' мс';
            chip.title = (k + 1) + '-й ответ. ' + result.message;
            if (!reduceMotion) await sleep(REVEAL_STEP_MS);
        }

        const ok = finished.filter((f) => f.result.ok).length;
        const slot = await (await fetch('/api/race/slot?' + query(p))).json();
        col.classList.remove('running');
        col.classList.add('done', slot.length > 1 ? 'doubled' : 'correct');
        col.querySelector('.score-ok b').textContent = ok;
        col.querySelector('.score-fail b').textContent = REQUESTS - ok;
        col.querySelector('.score-db').textContent = slot.length > 1
            ? 'В базе ' + bookings(slot.length) + ' на один слот — двойное бронирование'
            : slot.length === 1
                ? 'В базе ровно одна бронь: ' + slot[0].user
                : 'Ни одной брони — проверьте, что слот не в прошлом';
        return {useLock, ok, inDb: slot.length, room: p.roomName};
    }

    async function guarded(task) {
        if (running) return;
        running = true;
        document.querySelectorAll('.race-setup .btn, .lab .run').forEach((b) => { b.disabled = true; });
        try {
            await task();
        } catch (e) {
            Toast.show('error', 'Опыт прервался: ' + e.message);
        } finally {
            running = false;
            document.querySelectorAll('.race-setup .btn, .lab .run').forEach((b) => { b.disabled = false; });
        }
    }

    function report(r) {
        if (r.inDb > 1) {
            Toast.show('error', 'Без блокировки: ' + bookings(r.inDb) + ' комнаты «' + r.room + '» на один слот.');
        } else if (r.inDb === 1) {
            Toast.show('success', (r.useLock ? 'С блокировкой' : 'Без блокировки') +
                ': успешен ровно один запрос из ' + REQUESTS + '.');
        }
    }

    document.querySelectorAll('.lab-col').forEach(function (col) {
        resetColumn(col);
        col.querySelector('.score-db').textContent = 'Ещё не запускали';
        col.querySelector('.run').addEventListener('click', () => guarded(async () => report(await runColumn(col))));
    });

    // Опыты идут по очереди: одновременный запуск смешал бы их брони в одном слоте
    const runBoth = () => guarded(async function () {
        const [safe, unsafe] = document.querySelectorAll('.lab-col');
        const a = await runColumn(safe);
        const b = await runColumn(unsafe);
        Toast.show(b.inDb > 1 ? 'error' : 'success',
            'С блокировкой в базе ' + bookings(a.inDb) + ', без блокировки — ' + bookings(b.inDb) + '.');
    });
    $('runBoth').addEventListener('click', runBoth);

    // Ссылка /race#run сразу запускает оба опыта — удобно открыть на защите одним кликом
    if (location.hash === '#run') runBoth();
})();
