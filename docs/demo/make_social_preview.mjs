#!/usr/bin/env node
/*
 * Draws docs/images/social-preview.png (1280 x 640) for GitHub's social preview.
 *
 *     node docs/demo/make_social_preview.mjs [path to Chrome or Chromium]
 *
 * Uses the app's own Kabu drawing and fonts, and the screenshots in docs/images/.
 */
import { execFileSync } from 'node:child_process'
import { mkdtempSync, readFileSync, writeFileSync } from 'node:fs'
import { tmpdir } from 'node:os'
import { join } from 'node:path'
import { fileURLToPath, pathToFileURL } from 'node:url'

const root = fileURLToPath(new URL('../../', import.meta.url))
const res = join(root, 'app/src/main/res')
const images = join(root, 'docs/images')
const url = (...p) => pathToFileURL(join(...p)).href
const chrome = process.argv[2] ?? {
  win32: 'C:/Program Files/Google/Chrome/Application/chrome.exe',
  darwin: '/Applications/Google Chrome.app/Contents/MacOS/Google Chrome',
}[process.platform] ?? 'google-chrome'

/** An Android vector drawable as SVG: enough for Kabu's paths and groups. */
function svg(name) {
  const names = {
    pathData: 'd', fillColor: 'fill', strokeColor: 'stroke', strokeWidth: 'stroke-width', strokeLineCap: 'stroke-linecap',
    strokeLineJoin: 'stroke-linejoin', fillAlpha: 'fill-opacity', strokeAlpha: 'stroke-opacity',
  }
  const xml = readFileSync(join(res, 'drawable', name + '.xml'), 'utf8')
  const attrs = (tag) => Object.fromEntries([...tag.matchAll(/android:(\w+)="([^"]*)"/g)].map((m) => [m[1], m[2]]))
  const size = attrs(xml.match(/<vector[^>]*>/)[0])
  const body = [...xml.matchAll(/<(\/?)(group|path)\b([^>]*)>/g)].map(([, close, tag, rest]) => {
    if (close) return tag === 'group' ? '</g>' : ''
    const a = attrs(rest)
    if (tag === 'group') {
      const { translateX: x = 0, translateY: y = 0, rotation: r = 0, pivotX: px = 0, pivotY: py = 0, scaleX: sx = 1, scaleY: sy = 1 } = a
      return `<g transform="translate(${+x + +px} ${+y + +py}) rotate(${r}) scale(${sx} ${sy}) translate(${-px} ${-py})">`
    }
    const out = Object.entries(a).filter(([k]) => names[k]).map(([k, v]) => {
      const argb = v.match(/^#([0-9a-f]{2})([0-9a-f]{6})$/i)
      return `${names[k]}="${argb ? '#' + argb[2] + argb[1] : v}"`
    })
    return `<path ${a.fillColor ? '' : 'fill="none" '}${out.join(' ')}/>`
  })
  return `<svg class="kabu" viewBox="0 0 ${size.viewportWidth} ${size.viewportHeight}">${body.join('')}</svg>`
}

const cloud = (x, y, w) => `<svg style="left:${x}px;top:${y}px;width:${w}px" viewBox="0 -8 100 54"><path fill="#E4EEF8" d="M14 46a14 14 0 0 1 2-28 22 22 0 0 1 42-6 17 17 0 0 1 24 14 10 10 0 0 1 4 20z"/></svg>`

const html = `<!doctype html><meta charset="utf-8"><style>
@font-face{font-family:Baloo;src:url("${url(res, 'font/baloo2_variable.ttf')}");font-weight:400 800}
@font-face{font-family:Mukta;src:url("${url(res, 'font/mukta_medium.ttf')}");font-weight:500}
@font-face{font-family:Mukta;src:url("${url(res, 'font/mukta_bold.ttf')}");font-weight:700}
*{box-sizing:border-box;margin:0}
body{width:1280px;height:640px;overflow:hidden;position:relative;background:#CDDFF1;color:#16263F;font:500 22px/1.35 Mukta}
body>*{position:absolute}
.logo{left:72px;top:64px;width:80px}
h1{left:70px;top:150px;font:800 96px/1 Baloo}
h2{left:72px;top:262px;font:700 34px/1.2 Baloo}
.pitch{left:72px;top:356px;width:430px;color:#3D4D68}
ul{left:72px;top:446px;display:flex;gap:10px;padding:0;list-style:none}
li{background:#fff;border-radius:99px;padding:7px 18px;font-weight:700;font-size:18px;white-space:nowrap}
.link{left:72px;top:534px;font-size:20px;color:#3D4D68}
.kabu{left:532px;top:300px;width:270px}
.shot{border-radius:30px;width:270px;overflow:hidden;background:#fff;border:7px solid #fff;box-shadow:0 14px 34px #16263f38}
.shot img{display:block;width:100%}
</style><body>
${cloud(440, 60, 190)}${cloud(1130, 20, 210)}${cloud(560, 210, 130)}
<img class="logo" src="${url(images, 'memora-logo.png')}">
<h1>Memora</h1>
<h2>Never miss a birthday,<br>anniversary or festival.</h2>
<p class="pitch">Kabu brings the reminder. Your card is ready for WhatsApp, SMS or email.</p>
<ul><li>Free and open source</li><li>No ads</li><li>Android</li></ul>
<p class="link">github.com/smnexstudio/Memora</p>
<div class="shot" style="left:990px;top:110px;transform:rotate(3deg)"><img src="${url(images, 'screenshot-postcard.png')}"></div>
<div class="shot" style="left:770px;top:66px;transform:rotate(-2deg)"><img src="${url(images, 'screenshot-home.png')}"></div>
${svg('kabu_ready')}
</body>`

const dir = mkdtempSync(join(tmpdir(), 'memora-preview-'))
const page = join(dir, 'preview.html')
const out = join(images, 'social-preview.png')
writeFileSync(page, html)
execFileSync(chrome, [
  '--headless', '--disable-gpu', '--hide-scrollbars', '--allow-file-access-from-files', '--window-size=1280,640',
  `--user-data-dir=${join(dir, 'profile')}`, `--screenshot=${out}`, pathToFileURL(page).href,
], { stdio: 'ignore' })
console.log(`Wrote ${out}`)
