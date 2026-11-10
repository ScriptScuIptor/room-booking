// Главная страница: клик по свободному слоту открывает окно бронирования.
(function () {
    const modal = document.getElementById('bookingModal');
    const summary = document.getElementById('modalSummary');
    const roomInput = document.getElementById('formRoomId');
    const timeInput = document.getElementById('formStartTime');
    const topicInput = document.getElementById('formTopic');

    function freeSlotsInRow(cell) {
        // Сколько свободных слотов подряд начиная с выбранного — подсказка пользователю.
        let count = 0;
        for (let c = cell; c && c.classList.contains('free'); c = c.nextElementSibling) {
            count++;
        }
        return count;
    }

    document.querySelectorAll('td.slot.free').forEach(function (cell) {
        cell.addEventListener('click', function () {
            if (!window.HAS_USER) {
                alert('Сначала выберите себя в списке «Я» вверху страницы.');
                return;
            }
            const freeMinutes = Math.min(freeSlotsInRow(cell) * 30, 180);
            roomInput.value = cell.dataset.roomId;
            timeInput.value = cell.dataset.time;
            summary.textContent = 'Комната «' + cell.dataset.roomName + '», начало в ' + cell.dataset.time +
                '. Свободно подряд: ' + (freeMinutes >= 60 ? (freeMinutes / 60) + ' ч' : freeMinutes + ' мин') + '.';
            modal.hidden = false;
            topicInput.focus();
        });
    });

    function close() {
        modal.hidden = true;
    }

    document.getElementById('modalCancel').addEventListener('click', close);
    modal.addEventListener('click', function (e) {
        if (e.target === modal) close();
    });
    document.addEventListener('keydown', function (e) {
        if (e.key === 'Escape') close();
    });
})();
