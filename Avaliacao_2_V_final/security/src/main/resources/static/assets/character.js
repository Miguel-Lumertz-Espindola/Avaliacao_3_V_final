// Os quadros originais são compartilhados pelo painel, listagem e detalhes.
const framePaths = Array.from({ length: 13 }, (_, index) =>
  `/assets/personagem/frame_${String(index).padStart(3, '0')}.png`);
let preparation;

export function characterArt() {
  return '<span class="pixel-character" aria-hidden="true"></span>';
}

function preloadFrames() {
  if (!preparation) {
    preparation = Promise.all(framePaths.map(path => {
      const image = new Image();
      image.src = path;
      return image.decode();
    })).then(() => {
      // A sequência começa somente quando todos os quadros estão disponíveis.
      document.documentElement.classList.add('character-animation-ready');
    }).catch(() => {
      // Se algum quadro falhar, a arte permanece no primeiro quadro.
    });
  }
  return preparation;
}

export function prepareCharacterAnimation() {
  const preference = window.matchMedia('(prefers-reduced-motion: reduce)');
  if (!preference.matches) preloadFrames();
  preference.addEventListener('change', event => {
    if (!event.matches) preloadFrames();
  });
}
