// Главная страница: окно бронирования, подсказки над бронями и живая линия «сейчас».
(function () {
    const timeline = document.querySelector('.timeline');
    const modal = document.getElementById('bookingModal');
    const form = document.getElementById('bookingForm');
    const roomInput = document.getElementById('formRoomId');
    const timeInput = document.getElementById('formStartTime');
    const topicInput = document.getElementById('formTopic');
    const submitBtn = document.getElementById('modalSubmit');
    const modalRoom = document.getElementById('modalRoom');
    const modalTime = document.getElementById('modalTime');
    const freeHint = document.getElementById('modalFreeHint');
    const tip = document.getElementById('blockTip');

    const DAY_START = 8 * 60, DAY_END = 20 * 60;
    let lastFocus = null;

    const toMinutes = (hhmm) => { const [h, m] = hhmm.split(':').map(Number); return h * 60 + m; };
    const toHhmm = (min) => String(Math.floor(min / 60)).padStart(2, '0') + ':' + String(min % 60).padStart(2, '0');
    const formatDuration = (min) => {
        const h = Math.floor(min / 60), m = min % 60;
        return [h ? h + ' ч' : '', m ? m + ' мин' : ''].filter(Boolean).join(' ');
    };
    const duration = () => Number(form.querySelector('input[name="durationMinutes"]:checked').value);

    // ---------- Окно бронирования ----------

    function freeMinutesFrom(cell) {
        let count = 0;
        for (let c = cell; c && c.classList.contains('free'); c = c.nextElementSibling) count++;
        return count * 30;
    }

    function updateTime() {
        const start = toMinutes(timeInput.value);
        modalTime.textContent = timeInput.value + '–' + toHhmm(start + duration());
        const free = Number(freeHint.dataset.free || 0);
        const tooLong = start + duration() > DAY_END || duration() > free;
        freeHint.textContent = 'Свободно подряд: ' + formatDuration(free) +
            (tooLong ? '. Такая бронь пересечётся с другой или выйдет за 20:00 — сервер её не примет.' : '.');
        freeHint.classList.toggle('warn', tooLong);
    }

    function openModal(cell) {
        if (timeline.dataset.hasUser !== 'true') {
            Toast.show('info', 'Сначала выберите себя: нажмите на свой кружок справа вверху.');
            document.querySelector('.avatars .avatar')?.focus();
            return;
        }
        lastFocus = cell;
        roomInput.value = cell.dataset.roomId;
        timeInput.value = cell.dataset.time;
        modalRoom.textContent = cell.dataset.roomName;
        freeHint.dataset.free = Math.min(freeMinutesFrom(cell), DAY_END - toMinutes(cell.dataset.time));
        updateTime();
        modal.hidden = false;
        requestAnimationFrame(() => modal.classList.add('open'));
        topicInput.focus();
    }

    function closeModal() {
        modal.classList.remove('open');
        modal.hidden = true;
        lastFocus?.focus();
    }

    document.querySelectorAll('.cell.free').forEach((cell) => cell.addEventListener('click', () => openModal(cell)));
    form.querySelectorAll('input[name="durationMinutes"]').forEach((r) => r.addEventListener('change', updateTime));
    document.getElementById('modalCancel').addEventListener('click', closeModal);
    document.getElementById('modalClose').addEventListener('click', closeModal);
    modal.addEventListener('click', (e) => { if (e.target === modal) closeModal(); });
    document.addEventListener('keydown', (e) => { if (e.key === 'Escape' && !modal.hidden) closeModal(); });

    // Отправка без ухода со страницы: ответ показываем всплывающим уведомлением
    form.addEventListener('submit', async function (e) {
        e.preventDefault();
        submitBtn.disabled = true;
        submitBtn.textContent = 'Бронируем…';
        try {
            const resp = await fetch('/api/bookings', {
                method: 'POST',
                headers: {'Content-Type': 'application/x-www-form-urlencoded'},
                body: new URLSearchParams(new FormData(form))
            });
            const result = await resp.json();
            if (result.ok) {
                // Перерисовываем сетку, уведомление покажем уже на обновлённой странице
                Toast.showAfterReload('success', result.message, {highlight: result.bookingId});
                location.reload();
                return;
            }
            Toast.show('error', result.message); // окно остаётся открытым — можно поправить и повторить
        } catch (err) {
            Toast.show('error', 'Сервер не ответил. Проверьте, что приложение запущено, и попробуйте ещё раз.');
        }
        submitBtn.disabled = false;
        submitBtn.textContent = 'Забронировать';
    });

    // ---------- Подсказка над бронью ----------

    function showTip(block) {
        const mine = block.dataset.mine === 'true';
        tip.innerHTML = '';
        const title = document.createElement('strong');
        title.textContent = block.dataset.topic;
        const who = document.createElement('span');
        who.textContent = mine ? 'Ваша бронь' : 'Забронировал(а): ' + block.dataset.user;
        const where = document.createElement('span');
        where.textContent = block.dataset.room + ', ' + block.dataset.time;
        tip.append(title, who, where);
        tip.hidden = false;

        const r = block.getBoundingClientRect();
        const t = tip.getBoundingClientRect();
        let left = Math.min(Math.max(8, r.left + r.width / 2 - t.width / 2), window.innerWidth - t.width - 8);
        let top = r.top - t.height - 10;
        tip.classList.toggle('below', top < 8);
        if (top < 8) top = r.bottom + 10;
        tip.style.left = left + 'px';
        tip.style.top = top + 'px';
    }

    const hideTip = () => { tip.hidden = true; };
    document.querySelectorAll('.block').forEach(function (block) {
        block.addEventListener('mouseenter', () => showTip(block));
        block.addEventListener('focus', () => showTip(block));
        block.addEventListener('mouseleave', hideTip);
        block.addEventListener('blur', hideTip);
    });
    document.querySelector('.tl-scroll')?.addEventListener('scroll', hideTip, {passive: true});
    window.addEventListener('scroll', hideTip, {passive: true});

    // ---------- Линия «сейчас» ----------
    // Сервер нарисовал её на момент загрузки страницы; здесь сдвигаем её каждые 30 секунд.

    function tick() {
        if (timeline.dataset.isToday !== 'true') return;
        const now = new Date();
        const minutes = now.getHours() * 60 + now.getMinutes() + now.getSeconds() / 60;
        const pct = Math.min(100, Math.max(0, (minutes - DAY_START) / (DAY_END - DAY_START) * 100));
        timeline.style.setProperty('--past', pct + '%');
        const inWorkHours = minutes >= DAY_START && minutes < DAY_END;
        timeline.classList.toggle('no-now', !inWorkHours);
        if (inWorkHours) timeline.style.setProperty('--now', pct + '%');
        const label = timeline.querySelector('.now-label');
        if (label) label.textContent = toHhmm(Math.floor(minutes));

        // Слот, который начался, больше не забронировать — гасим его
        document.querySelectorAll('.cell.free').forEach(function (cell) {
            if (toMinutes(cell.dataset.time) < minutes) {
                cell.classList.replace('free', 'past');
                cell.disabled = true;
            }
        });
    }

    tick();
    setInterval(tick, 30000);
})();
