import { api, all } from './api.js';

const escape = value => String(value ?? '').replace(/[&<>"']/g, char => ({ '&':'&amp;', '<':'&lt;', '>':'&gt;', '"':'&quot;', "'":'&#39;' }[char]));
let lifecycle;
let lastCharacter = '';

export function resetMestre() { lifecycle?.abort(); lifecycle = null; lastCharacter = ''; }

export function mestrePanel() {
  return `<section class="panel mestre-panel" id="mestre-rpg" aria-labelledby="mestre-title">
    <div class="panel-head mestre-heading"><div><span class="eyebrow">UMA HISTÓRIA CONSTRUÍDA COM VOCÊ</span><h2 id="mestre-title">Mestre da Guilda <span class="badge">IA local</span></h2><p>O mestre narra a cena. Você escolhe o próximo passo.</p></div><span class="mestre-symbol" aria-hidden="true">✧</span></div>
    <div class="panel-body"><p class="mestre-feedback muted" role="status">Preparando a mesa...</p>
      <div class="mestre-controls" hidden><label>Personagem<select data-rpg="character" aria-label="Personagem da aventura"></select></label><button class="button secondary" data-rpg="refresh" type="button">Atualizar conversa</button><button class="button primary" data-rpg="start" type="button">Começar aventura</button></div>
      <details class="mestre-theme" hidden><summary>Tema para uma nova aventura <span class="muted">(opcional)</span></summary><label class="sr-only" for="rpg-theme">Tema da aventura</label><input id="rpg-theme" maxlength="300" placeholder="Ex.: um mistério nas ruínas da floresta"></details>
      <div class="mestre-restart notice" hidden><p>Começar uma nova aventura substituirá esta conversa depois que o mestre responder. Deseja continuar?</p><button class="button primary small" data-rpg="confirm-start" type="button">Começar nova aventura</button> <button class="button secondary small" data-rpg="cancel-start" type="button">Manter esta história</button></div>
      <div class="mestre-conversation" role="log" aria-label="Conversa com o mestre de RPG" aria-live="polite" aria-relevant="additions text"></div>
      <form id="mestre-action-form" hidden><label for="rpg-action">O que seu personagem faz?</label><textarea id="rpg-action" name="acao" maxlength="1000" rows="3" placeholder="Eu observo a porta, procuro marcas no chão e pergunto ao guardião quem esteve aqui antes." required></textarea><div class="mestre-composer-footer"><small class="muted"><span data-rpg="counter">0</span>/1000 caracteres · Ctrl + Enter para enviar</small><button class="button primary" type="submit">Enviar ação →</button></div></form>
      <p class="mestre-footnote muted">A aventura fica salva por conta e personagem. A narração é fictícia; recompensas e alterações no jogo seguem as regras do sistema.</p>
    </div></section>`;
}

export async function mountMestre(root) {
  lifecycle?.abort(); lifecycle = new AbortController();
  const signal = lifecycle.signal;
  const find = selector => root.querySelector(selector);
  const alive = () => !signal.aborted && root.isConnected;
  const feedback = find('.mestre-feedback');
  const select = find('[data-rpg="character"]');
  const action = find('#rpg-action');
  const theme = find('#rpg-theme');
  const conversation = find('.mestre-conversation');
  let settings, current, busy = false, timer, command;
  signal.addEventListener('abort', () => clearTimeout(timer), { once: true });
  const say = (text, error = false) => { feedback.textContent = text; feedback.classList.toggle('mestre-error', error); };
  function controls() {
    const started = Boolean(current?.mensagens.length);
    const limit = current && current.turnos >= current.limiteTurnos;
    select.disabled = busy;
    theme.disabled = busy || !settings?.disponivel;
    find('[data-rpg="start"]').disabled = busy || !settings?.disponivel;
    find('[data-rpg="start"]').textContent = started ? 'Nova aventura' : 'Começar aventura';
    find('#mestre-action-form').hidden = !started;
    action.disabled = busy || !settings?.disponivel || limit;
    find('#mestre-action-form button').disabled = action.disabled;
    find('[data-rpg="confirm-start"]').disabled = busy;
    if (busy) say('O mestre local está narrando... A primeira resposta pode demorar enquanto o modelo carrega.');
    else if (!settings?.disponivel) say(settings?.mensagem || 'O mestre está indisponível no momento.');
    else if (limit) say('Esta aventura chegou ao limite de 20 ações. Você pode ler o histórico ou começar uma nova história.');
    else say(started ? `Sua vez · ${current.turnos} de ${current.limiteTurnos} ações nesta aventura.` : 'Escolha um tema ou deixe o mestre surpreender você.');
  }
  function show(data) {
    current = data; busy = data.gerando;
    conversation.innerHTML = data.mensagens.length ? data.mensagens.map(message => `<article class="mestre-message ${message.autor === 'MESTRE' ? 'from-master' : 'from-player'}"><strong>${message.autor === 'MESTRE' ? '✧ Mestre da Guilda' : 'Você'}</strong><p>${escape(message.texto)}</p></article>`).join('') : '<div class="mestre-empty"><span aria-hidden="true">✧</span><h3>Sua próxima história ainda não foi escrita.</h3><p>Comece uma aventura e descubra a primeira cena. Depois, conte ao mestre o que seu personagem quer fazer.</p></div>';
    controls(); conversation.scrollTop = conversation.scrollHeight;
  }
  function schedule() {
    clearTimeout(timer);
    if (alive() && current?.gerando) timer = setTimeout(() => load(false), 2500);
  }
  async function load(announce = true) {
    const id = select.value;
    if (announce) say('Buscando a história deste personagem...');
    try {
      const data = await api(`/ia/mestre/personagens/${id}/aventura`);
      if (!alive() || select.value !== id) return;
      show(data); schedule();
    } catch (error) { if (alive()) { busy = false; controls(); say(error.message, true); } }
  }
  async function generate(start) {
    if (busy || !current || !settings?.disponivel) return;
    const id = select.value;
    const text = start ? theme.value.trim() : action.value.trim();
    if (!start && !text) { action.focus(); return; }
    const signature = JSON.stringify([id,start,current.revisao,text]);
    if (!command || command.signature !== signature) command = { signature, body: { requisicaoId: crypto.randomUUID(), revisao: current.revisao, ...(start ? { tema: text } : { acao: text }) } };
    busy = true; controls(); find('.mestre-restart').hidden = true; clearTimeout(timer);
    try {
      const data = await api(`/ia/mestre/personagens/${id}/${start ? 'iniciar' : 'acoes'}`, { method: 'POST', body: command.body, timeoutMs: 135000 });
      if (!alive() || select.value !== id) return;
      command = null; action.value = ''; find('[data-rpg="counter"]').textContent = '0'; show(data);
      if (!action.disabled) action.focus();
    } catch (error) {
      if (!alive()) return;
      busy = false;
      // Consulta o estado após conflito/timeout: a geração pode ter terminado no servidor.
      if (error.status === 409 || error.status === 0) await load(false);
      controls(); say(error.message, true); schedule();
    }
  }
  try {
    const [status, characters] = await Promise.all([api('/ia/mestre/status'), all('/personagens')]);
    if (!alive()) return;
    settings = status;
    if (!characters.length) {
      say('Crie um personagem para começar sua aventura.');
      conversation.innerHTML = '<div class="mestre-empty"><h3>Seu personagem é o protagonista.</h3><p>Cadastre um perfil de jogador e um personagem para abrir sua mesa de RPG.</p><a class="button secondary" href="#personagens">Ir para personagens</a></div>';
      return;
    }
    select.innerHTML = characters.map(character => `<option value="${character.id}">${escape(character.nome)} · ${escape(character.classe)}</option>`).join('');
    if (characters.some(character => String(character.id) === lastCharacter)) select.value = lastCharacter;
    find('.mestre-controls').hidden = false; find('.mestre-theme').hidden = false;
    select.addEventListener('change', () => { lastCharacter = select.value; current = null; command = null; action.value = ''; find('[data-rpg="counter"]').textContent = '0'; find('.mestre-restart').hidden = true; load(); }, { signal });
    find('[data-rpg="refresh"]').addEventListener('click', async () => {
      try { const status = await api('/ia/mestre/status'); if (!alive()) return; settings = status; await load(); }
      catch (error) { if (alive()) say(error.message, true); }
    }, { signal });
    find('[data-rpg="start"]').addEventListener('click', () => {
      if (current?.mensagens.length) find('.mestre-restart').hidden = false;
      else generate(true);
    }, { signal });
    find('[data-rpg="confirm-start"]').addEventListener('click', () => generate(true), { signal });
    find('[data-rpg="cancel-start"]').addEventListener('click', () => { find('.mestre-restart').hidden = true; }, { signal });
    find('#mestre-action-form').addEventListener('submit', event => { event.preventDefault(); generate(false); }, { signal });
    action.addEventListener('input', () => { find('[data-rpg="counter"]').textContent = String(action.value.length); }, { signal });
    action.addEventListener('keydown', event => { if (event.ctrlKey && event.key === 'Enter') { event.preventDefault(); find('#mestre-action-form').requestSubmit(); } }, { signal });
    await load();
  } catch (error) { if (alive()) say(error.message, true); }
}
