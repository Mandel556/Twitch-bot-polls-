// Small helpers shared by the setup page and the control panel.

async function api(path, body) {
    const opts = body === undefined
        ? {}
        : { method: 'POST', headers: { 'Content-Type': 'application/json' }, body: JSON.stringify(body) };
    let res;
    try {
        res = await fetch(path, opts);
    } catch (e) {
        throw new Error('The bot app is not running. Start it again and refresh this page.');
    }
    const data = await res.json().catch(() => ({}));
    if (!res.ok) throw new Error(data.error || data.message || 'Something went wrong (' + res.status + ').');
    return data;
}

function escapeHtml(text) {
    return String(text).replace(/[&<>"']/g, c => ({ '&': '&amp;', '<': '&lt;', '>': '&gt;', '"': '&quot;', "'": '&#39;' }[c]));
}

function toast(message) {
    let el = document.getElementById('toast');
    if (!el) {
        el = document.createElement('div');
        el.id = 'toast';
        el.className = 'toast';
        document.body.appendChild(el);
    }
    el.textContent = message;
    el.classList.add('show');
    clearTimeout(el._t);
    el._t = setTimeout(() => el.classList.remove('show'), 2200);
}

async function copyText(text) {
    try {
        await navigator.clipboard.writeText(text);
    } catch (e) {
        const ta = document.createElement('textarea');
        ta.value = text;
        document.body.appendChild(ta);
        ta.select();
        document.execCommand('copy');
        ta.remove();
    }
    toast('Copied!');
}

/** Sends the streamer to Twitch to log in; Twitch sends them back to /auth/callback. */
function connectWithTwitch(clientId, redirectUri) {
    const state = Math.random().toString(36).slice(2) + Date.now().toString(36);
    try { sessionStorage.setItem('twitchAuthState', state); } catch (e) { /* ignore */ }
    const params = new URLSearchParams({
        response_type: 'token',
        client_id: clientId,
        redirect_uri: redirectUri,
        scope: 'chat:read chat:edit',
        state: state,
        force_verify: 'true',
    });
    window.location.href = 'https://id.twitch.tv/oauth2/authorize?' + params.toString();
}
