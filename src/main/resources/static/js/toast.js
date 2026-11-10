// Всплывающие уведомления: общие для всех страниц.
(function () {
    const HIDE_AFTER_MS = 6000;
    const STORAGE_KEY = 'pendingToast';

    function container() {
        let box = document.getElementById('toasts');
        if (!box) {
            box = document.createElement('div');
            box.id = 'toasts';
            box.className = 'toasts';
            box.setAttribute('aria-live', 'polite');
            document.body.appendChild(box);
        }
        return box;
    }

    function dismiss(toast) {
        if (!toast.isConnected || toast.classList.contains('leaving')) return;
        toast.classList.add('leaving');
        toast.addEventListener('animationend', () => toast.remove(), {once: true});
        setTimeout(() => toast.remove(), 400); // если анимации отключены
    }

    function arm(toast) {
        toast.querySelector('.toast-close')?.addEventListener('click', () => dismiss(toast));
        let timer = setTimeout(() => dismiss(toast), HIDE_AFTER_MS);
        // Пока курсор над уведомлением — не скрываем, чтобы успели дочитать
        toast.addEventListener('mouseenter', () => clearTimeout(timer));
        toast.addEventListener('mouseleave', () => { timer = setTimeout(() => dismiss(toast), 2500); });
    }

    /** Показать уведомление: type = 'success' | 'error' | 'info'. */
    function show(type, text) {
        const toast = document.createElement('div');
        toast.className = 'toast ' + type;
        toast.setAttribute('role', type === 'error' ? 'alert' : 'status');
        const icon = document.createElement('span');
        icon.className = 'toast-icon';
        icon.setAttribute('aria-hidden', 'true');
        icon.textContent = {success: '✓', error: '!', info: 'i'}[type] || 'i';
        const body = document.createElement('span');
        body.className = 'toast-text';
        body.textContent = text;
        const close = document.createElement('button');
        close.type = 'button';
        close.className = 'toast-close';
        close.setAttribute('aria-label', 'Закрыть');
        close.textContent = '×';
        toast.append(icon, body, close);
        container().appendChild(toast);
        arm(toast);
        return toast;
    }

    /** Отложить уведомление до перезагрузки страницы (после успешной брони обновляем сетку). */
    function showAfterReload(type, text, extra) {
        try {
            sessionStorage.setItem(STORAGE_KEY, JSON.stringify(Object.assign({type, text}, extra || {})));
        } catch (e) { /* хранилище недоступно — просто не покажем */ }
    }

    function takePending() {
        try {
            const raw = sessionStorage.getItem(STORAGE_KEY);
            sessionStorage.removeItem(STORAGE_KEY);
            return raw ? JSON.parse(raw) : null;
        } catch (e) {
            return null;
        }
    }

    window.Toast = {show, showAfterReload, takePending};

    document.addEventListener('DOMContentLoaded', function () {
        document.querySelectorAll('#toasts .toast').forEach(arm); // flash-сообщения сервера
        const pending = takePending();
        if (pending) {
            show(pending.type, pending.text);
            if (pending.highlight) {
                document.querySelector('[data-booking-id="' + pending.highlight + '"]')?.classList.add('just-added');
            }
        }
    });
})();
