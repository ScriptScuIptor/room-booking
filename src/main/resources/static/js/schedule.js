// Главная страница: клик по свободному слоту открывает окно бронирования.
(function () {
    const modal = document.getElementById('bookingModal');
    const roomInput = document.getElementById('formRoomId');
    const timeInput = document.getElementById('formStartTime');
    const topicInput = document.getElementById('formTopic');
    const durationSelect = document.getElementById('formDuration');
    const modalRoom = document.getElementById('modalRoom');
    const modalTime = document.getElementById('modalTime');
    const freeHint = document.getElementById('modalFreeHint');

    function toMinutes(hhmm) {
        const [h, m] = hhmm.split(':').map(Number);
        return h * 60 + m;
    }

    function toHhmm(minutes) {
        const h = Math.floor(minutes / 60), m = minutes % 60;
        return String(h).padStart(2, '0') + ':' + String(m).padStart(2, '0');
    }

    function formatDuration(minutes) {
        const h = Math.floor(minutes / 60), m = minutes % 60;
        return [h ? h + ' ч' : '', m ? m + ' мин' : ''].filter(Boolean).join(' ');
    }

    // Сколько минут свободно подряд начиная с выбранного слота (только подсказка — проверяет сервер)
    function freeMinutesFrom(cell) {
        let count = 0;
        for (let c = cell; c && c.classList.contains('free'); c = c.nextElementSibling) {
            count++;
        }
        return count * 30;
    }

    function updateTime() {
        const start = toMinutes(timeInput.value);
        modalTime.textContent = timeInput.value + ' – ' + toHhmm(start + Number(durationSelect.value));
    }

    function open(cell) {
        if (!window.HAS_USER) {
            document.querySelector('#messages .alert.info')?.scrollIntoView({behavior: 'smooth'});
            document.getElementById('userId').focus();
            return;
        }
        roomInput.value = cell.dataset.roomId;
        timeInput.value = cell.dataset.time;
        modalRoom.textContent = cell.dataset.roomName;
        freeHint.textContent = 'Свободно подряд: ' + formatDuration(freeMinutesFrom(cell)) + '.';
        updateTime();
        modal.hidden = false;
        topicInput.focus();
    }

    function close() {
        modal.hidden = true;
    }

    document.querySelectorAll('td.slot.free').forEach(function (cell) {
        cell.addEventListener('click', () => open(cell));
        cell.addEventListener('keydown', (e) => {
            if (e.key === 'Enter' || e.key === ' ') {
                e.preventDefault();
                open(cell);
            }
        });
    });

    durationSelect.addEventListener('change', updateTime);
    document.getElementById('modalCancel').addEventListener('click', close);
    modal.addEventListener('click', (e) => { if (e.target === modal) close(); });
    document.addEventListener('keydown', (e) => { if (e.key === 'Escape') close(); });
})();
