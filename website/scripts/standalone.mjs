import { copyFile, mkdir, readFile, writeFile } from 'node:fs/promises'

const directory = new URL('../dist/', import.meta.url)
const page = await readFile(new URL('index.html', directory), 'utf8')
const scriptTag = /<script type="module"[^>]* src="([^"]+)"><\/script>/
const styleTag = /<link rel="stylesheet"[^>]* href="([^"]+)">/
const scriptPath = page.match(scriptTag)?.[1]
const stylePath = page.match(styleTag)?.[1]
if (!scriptPath || !stylePath) throw new Error('The offline preview needs one bundled script and stylesheet.')
const [script, style] = await Promise.all([
  readFile(new URL(scriptPath, directory), 'utf8'),
  readFile(new URL(stylePath, directory), 'utf8'),
])
const offline = page
  .replace(scriptTag, () => '<script type="module">' + script.replaceAll('</script', '<\\/script') + '</script>')
  .replace(styleTag, () => '<style>' + style + '</style>')
await writeFile(new URL('Aventyr.html', directory), offline)

const licenses = new URL('licenses/', directory)
await mkdir(licenses, { recursive: true })
await copyFile(new URL('../node_modules/@fontsource-variable/ibm-plex-sans/LICENSE', import.meta.url), new URL('ibm-plex-sans.txt', licenses))
