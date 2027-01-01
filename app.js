const $ = selector => document.querySelector(selector);
const en = document.documentElement.lang === 'en' || new URLSearchParams(location.search).get('lang') === 'en';
const lang = en ? 'en' : 'de';
const t = (de, english) => en ? english : de;
if (en) {
  document.documentElement.lang = lang;
  document.title = 'M24 FakeMotor — Engine sound simulator for Android with GPS and OBD2';
  document.querySelectorAll('[data-en]').forEach(node => node.textContent = node.dataset.en);
  document.querySelectorAll('[data-src-en]').forEach(img => {
    img.src = img.dataset.srcEn;
    img.alt = img.dataset.altEn;
  });
  $('#lang').firstChild.data = 'EN ';
  $('#lang').href = './';
}
$('#lang').ariaLabel = t('Switch to English', 'Auf Deutsch wechseln');
$('#android-auto a').onclick = () => { $('#auto-setup').open = true; };

async function loadRelease() {
  // Keep the permanent release link if GitHub is unavailable or changes the package format.
  try {
    const response = await fetch('https://api.github.com/repos/meuse24/FakeMotor/releases/latest');
    if (!response.ok) return;
    const {assets, tag_name} = await response.json();
    const apk = assets.find(file => /^M24-FakeMotor-[\d.]+\.apk$/i.test(file.name));
    if (!apk || tag_name.localeCompare('v0.9.8', 'en', {numeric:true}) < 0) return;
    $('.primary').href = apk.browser_download_url;
    const size = (apk.size / 1e6).toLocaleString(lang, {maximumFractionDigits:1});
    $('#release').textContent = tag_name + '  ·  ' + size + ' MB  ·  Android 8.0+';
  } catch { /* Offline preview */ }
}
loadRelease();

const audio = $('#sound audio');
const theme = $('#theme');
const music = $('#music');
const modal = $('dialog');
const video = $('video');
theme.src = 'media/theme-' + lang + '.ogg';
theme.volume = 0.45;
music.title = t('Null Zylinder, voll Karacho', 'Zero Cylinders, Full Throttle');
const musicLabel = $('#music span');
let musicEnabled = true;
let waitingForClick = false;
function showMusic(active, label) {
  music.setAttribute('aria-pressed', active);
  musicLabel.textContent = label;
}
async function syncMusic() {
  if (!musicEnabled || !audio.paused || modal.open) {
    theme.pause();
    showMusic(musicEnabled, musicEnabled ? t('Musik pausiert','Music paused') : t('Musik starten','Play music'));
    return;
  }
  waitingForClick = false;
  showMusic(true, t('Musik lädt …','Loading music…'));
  try {
    await theme.play();
    if (!theme.paused) showMusic(true, t('Musik stoppen','Stop music'));
  } catch (error) {
    if (error.name === 'AbortError' || !musicEnabled) return;
    waitingForClick = error.name === 'NotAllowedError';
    musicEnabled = false;
    showMusic(false, waitingForClick ? t('Musik starten','Play music') : t('Ladefehler · erneut versuchen','Load failed · Retry'));
  }
}
music.onclick = () => {
  musicEnabled = !musicEnabled;
  if (theme.error) theme.load();
  syncMusic();
};
document.addEventListener('click', event => {
  if (!waitingForClick || music.contains(event.target)) return;
  waitingForClick = false;
  musicEnabled = true;
  syncMusic();
});
audio.addEventListener('play', syncMusic);
audio.addEventListener('pause', syncMusic);
syncMusic();
const select = $('select');
const seek = $('input');
const engines = {
  'classic-v8': t('V8 klassisch','Classic V8'),
  'sport-v8': t('V8 Sport','Sport V8'),
  'diesel-pickup': 'Diesel Pickup',
  'rumble-v8': t('V8 Grollen','Rumble V8'),
  'v-twin': 'V-Twin',
  starship: t('Raumschiff','Starship')
};
for (const [file, name] of Object.entries(engines)) select.add(new Option(name,file));
select.ariaLabel = t('Motor wählen','Select engine');
seek.ariaLabel = t('Position der Hörprobe','Audio position');
function updatePlayer() {
  const playing = !audio.paused;
  $('.toggle use').setAttribute('href', playing ? '#pause' : '#play');
  $('.toggle').ariaLabel = playing ? 'Pause' : t('Hörprobe starten','Play sample');
  $('.volume use').setAttribute('href', audio.muted ? '#mute' : '#volume');
  $('.volume').ariaLabel = audio.muted ? t('Ton an','Unmute') : t('Stummschalten','Mute');
}
function progress() {
  seek.value = audio.currentTime;
  $('time').textContent = '0:' + String(Math.floor(audio.currentTime)).padStart(2,'0') + ' / 0:10';
  const bars = $('.wave').children;
  for (let i=0; i<bars.length; i++) bars[i].classList.toggle('past', i < bars.length * seek.value / 10);
}
async function playMedia(media) {
  try {
    await media.play();
  } catch (error) {
    // Switching engines or closing the trailer can cancel a pending play request.
    if (error.name !== 'AbortError') throw error;
  }
}
function changeEngine() {
  const resume = !audio.paused;
  audio.src = 'media/' + select.value + '.mp3';
  $('.engine span').textContent = engines[select.value];
  $('.wave').replaceChildren(...waves[select.value].map(level => {
    const bar = document.createElement('i');
    bar.style.height = Math.max(6,level) + '%';
    return bar;
  }));
  progress();
  if (resume) playMedia(audio);
}
select.onchange = changeEngine;
$('.toggle').onclick = () => audio.paused ? playMedia(audio) : audio.pause();
$('.volume').onclick = () => audio.muted = !audio.muted;
audio.onvolumechange = audio.onplay = audio.onpause = updatePlayer;
audio.ontimeupdate = progress;
seek.oninput = () => audio.currentTime = Number(seek.value);
changeEngine();
updatePlayer();

$('.trailer').onclick = () => {
  video.poster = 'media/trailer-' + lang + '.webp';
  modal.showModal();
  theme.pause();
  audio.pause();
  if (!video.src) video.src = 'media/' + lang + '.mp4?v=098';
  playMedia(video);
};
$('.close').ariaLabel = t('Schließen','Close');
modal.onclick = event => {
  if (event.target !== video) modal.close();
};
modal.onclose = () => {
  video.pause();
  syncMusic();
};

const gallery = $('.gallery');
const shots = [
  [1, 'Cockpit mit Drehzahlmesser', 'Cockpit with tachometer'],
  [2, 'Sprint mit Startampel', 'Sprint with starting lights'],
  [3, 'Live mit simuliertem GPS-Signal', 'Live with simulated GPS input'],
  [4, 'Motorenwerkstatt', 'Engine workshop'],
  [5, 'Klangregler', 'Sound controls'],
  [6, 'Prüfstand', 'Dyno'],
  [7, 'Setup mit Motorauswahl', 'Setup with engine selection'],
];
shots.forEach(([id, de, english]) => {
  const img = new Image();
  img.alt = t(de, english);
  img.loading = 'lazy';
  img.width = 1080;
  img.height = 1920;
  img.src = 'media/' + lang + '-' + id + '.webp?v=098';
  gallery.append(img);
});
function slide(direction) {
  const end = gallery.scrollWidth - gallery.clientWidth;
  const step = gallery.children[1].offsetLeft - gallery.children[0].offsetLeft;
  let left = gallery.scrollLeft + step * direction;
  if (direction > 0 && gallery.scrollLeft >= end - 1) left = 0;
  if (direction < 0 && gallery.scrollLeft <= 1) left = end;
  gallery.scrollTo({left, behavior:matchMedia('(prefers-reduced-motion: reduce)').matches ? 'instant' : 'smooth'});
}
$('.prev').ariaLabel = t('Vorheriges Bild','Previous image');
$('.next').ariaLabel = t('Nächstes Bild','Next image');
$('.prev').onclick = () => slide(-1);
$('.next').onclick = () => slide(1);

