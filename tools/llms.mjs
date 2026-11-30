// Writes the files for developers' AI agents next to the Javadoc site (tools/reference.sh runs it,
// and the public repository's docs.yml runs that, so this file is part of the public export):
//   SITE/llms.txt          the llmstxt.org index: what the SDK is, then links to markdown pages
//   SITE/md/guide/*.md     an Overview page (the README's introduction) and one page per README
//                          section; a link to a README heading points at the page holding it, and a
//                          relative link at the file in the public repository on GitHub
//   SITE/llms-full.txt     an index of the parts below (one file of every page was about 1.7 MB, too
//                          big for most model contexts)
//   SITE/llms-full-<area>[-N].txt   every linked page, split by area and packed in order into parts
//                          of at most LLMS_PART_LIMIT bytes (default 102400); llms.txt links each
//                          part. The areas follow the packages: guides; core (co.astrada.client and
//                          its auth, oauth, http and pagination packages); api (the API classes);
//                          banking (the Bank* and TransactionMatch* API classes and models); sandbox
//                          (the sandbox package and SandboxApi); webhooks; models (the other models)
// The reference pages (SITE/md/reference, one per package and per public type) come from
// tools/MarkdownDoclet.java, run over the same sources as the HTML Javadoc. The packages and the
// types outside co.astrada.client.model are listed under "API reference", and the models under
// "Optional".
// It fails when a link in llms.txt, a guide page or a reference page points at a page or file
// that does not exist, or when the guides, packages or classes come out empty (a changed README or
// doclet layout), or when a part is over the limit (naming the part and its size).
//   node tools/llms.mjs [SITE] [README.md]
//   LLMS_PART_LIMIT the most bytes one llms-full part may hold (default 102400)
//   LLMS_BASE_URL   where the site is served (default https://fidellimited.github.io/astrada-java/)
//   LLMS_GROUP_ID, LLMS_ARTIFACT_ID, LLMS_VERSION, LLMS_REPO_URL   the project's coordinates and
//                   GitHub URL (tools/reference.sh sets them; default: read from pom.xml)
import { existsSync, mkdirSync, readdirSync, readFileSync, rmSync, writeFileSync } from 'node:fs';
import { basename, dirname, join, normalize } from 'node:path';

const site = process.argv[2] ?? 'site';
const readme = process.argv[3] ?? 'README.md';
const base = (process.env.LLMS_BASE_URL ?? 'https://fidellimited.github.io/astrada-java/').replace(/\/?$/, '/');
const problems = [];

// The project's own coordinates. tools/reference.sh reads them with mvn help:evaluate and passes
// them in LLMS_GROUP_ID, LLMS_ARTIFACT_ID, LLMS_VERSION and LLMS_REPO_URL; without those, they are
// the <groupId>, <artifactId>, <version> and <url> directly under <project> in pom.xml (the
// <parent>, <scm>, <licenses> and other blocks are left out first, so their tags are never read).
const pom = existsSync('pom.xml') ? readFileSync('pom.xml', 'utf8') : '';
const NESTED = ['parent', 'scm', 'licenses', 'developers', 'contributors', 'organization', 'mailingLists',
  'issueManagement', 'ciManagement', 'distributionManagement', 'dependencyManagement', 'dependencies',
  'build', 'reporting', 'profiles', 'repositories', 'pluginRepositories', 'properties', 'modules'];
const own = NESTED.reduce((text, tag) => text.replace(new RegExp(`<${tag}(?:\\s[^>]*)?>[\\s\\S]*?</${tag}>`, 'g'), ''),
  pom.replace(/<!--[\s\S]*?-->/g, ''));
const first = (tag) => new RegExp(`<${tag}>([^<]+)</${tag}>`).exec(own)?.[1]?.trim() ?? '';
const coordinates = `${process.env.LLMS_GROUP_ID || first('groupId')}:${process.env.LLMS_ARTIFACT_ID || first('artifactId')}`;
const version = process.env.LLMS_VERSION || first('version');
// The public repository on GitHub, where the README's relative links (docs/, CHANGELOG.md) live.
const repoUrl = (process.env.LLMS_REPO_URL || first('url')).replace(/\/+$/, '');
if (!/^https:\/\/github\.com\/[\w.-]+\/[\w.-]+$/.test(repoUrl)) {
  console.error(`llms: the project URL "${repoUrl}" is not a https://github.com/OWNER/REPO repository, so every repository link would point at the wrong place; check <url> in pom.xml`);
  process.exit(1);
}
const repoBlob = `${repoUrl}/blob/main/`;
const repoRaw = `${repoUrl}/raw/main/`;

// The introduction (before the first "## ") and the sections, split outside code fences. Every
// heading's GitHub anchor is kept with the section that holds it (-1 for the introduction). Like
// GitHub (github-slugger), a repeated heading gets -1, -2 ..., skipping any anchor already taken,
// so "Example", "Example", "Example 1" give example, example-1 and example-1-1.
const intro = [];
const sections = [];
const anchors = new Map();
const ghAnchor = (title) => {
  // From the heading's rendered text, as GitHub does: a link or image shows only its text.
  const anchor = title.replace(/!?\[([^\]]*)\]\([^)]*\)/g, '$1').toLowerCase().replace(/[^\p{L}\p{N} _-]/gu, '').replace(/ /g, '-');
  let result = anchor;
  for (let n = 1; anchors.has(result); n += 1) result = `${anchor}-${n}`;
  return result;
};
let current = null;
let fence = null;
for (const line of readFileSync(readme, 'utf8').split('\n')) {
  // A fence is three or more ` or ~ (an info string may follow), closed by a line of only the same
  // character, at least as long (CommonMark; the CODE pattern below uses the same rule).
  const opens = !fence && /^ {0,3}(`{3,}|~{3,})/.exec(line)?.[1];
  const closes = fence && /^ {0,3}(`{3,}|~{3,})[ \t]*$/.exec(line)?.[1];
  const inCode = Boolean(fence || opens);
  if (opens) fence = opens;
  else if (closes && closes[0] === fence[0] && closes.length >= fence.length) fence = null;
  const heading = !inCode && /^(#{1,6}) (.+)$/.exec(line);
  if (heading && heading[1] === '##') {
    current = { title: heading[2].trim(), lines: [] };
    sections.push(current);
  }
  if (heading) anchors.set(ghAnchor(heading[2].trim()), sections.length - 1);
  if (heading && heading[1] === '##') continue;
  if (current) current.lines.push(line);
  else if (!/^# /.test(line)) intro.push(line);
}
const slug = (title) => title.toLowerCase().replace(/[^a-z0-9]+/g, '-').replace(/^-|-$/g, '');
const skip = new Set(['support', 'license', 'licence']);
const kept = sections.filter((s) => !skip.has(slug(s.title)));
const pagePath = new Map(kept.map((s) => [s, `md/guide/${slug(s.title)}.md`]));
const login = [...pagePath].find(([s]) => slug(s.title) === 'log-in')?.[1];
const readmeDir = dirname(readme);
const readmeName = basename(readme);
// Fenced blocks (three or more ` or ~, to a closing fence of the same character at least as long,
// or to the end) and inline code spans (a run of backticks to a run of the same length, within a
// paragraph): links are never read inside them (`handlers[type](event)`). Indented code blocks are
// not recognised; the README and the doclet output do not use them.
const CODE = /^ {0,3}(`{3,}|~{3,})[^\n]*\n[\s\S]*?(?:^ {0,3}\1(?:(?<=`)`*|(?<=~)~*)[ \t]*$|(?![\s\S]))|(?<!`)(`+)(?!`)(?:[^\n]|\n(?!\n))*?(?<!`)\2(?!`)/gm;
// Text and code in turn: even indexes are text, odd ones code.
const splitCode = (text) => {
  const parts = [];
  let last = 0;
  for (const m of text.matchAll(CODE)) {
    parts.push(text.slice(last, m.index), m[0]);
    last = m.index + m[0].length;
  }
  parts.push(text.slice(last));
  return parts;
};
const outsideCode = (text, change) => splitCode(text).map((part, i) => (i % 2 ? part : change(part))).join('');
// A link target: no spaces, and parentheses only in balanced pairs one level deep, as GitHub reads
// [x](https://en.wikipedia.org/wiki/Java_(programming_language)). A deeper nesting is not read, and
// the build fails on it (UNREAD_LINK below), so it never passes unchecked.
const TARGET = String.raw`(?:[^()\s]|\([^()\s]*\))+`;
const LINK = new RegExp(String.raw`\]\((${TARGET})\)`, 'g');
const IMAGE = new RegExp(String.raw`(!\[[^\]\n]*\]\()(${TARGET})\)`, 'g');
// The paths the public repository receives, from scripts/public-export.sh's ALLOWLIST; null when
// there is no export script (in the public repository every file there is exported). Entries may be
// quoted, end in / or be followed by a # comment, and are literal paths (a glob would match
// nothing); an export script whose ALLOWLIST cannot be read stops the build, so a changed script is
// not reported as a broken link.
const exportScript = join(readmeDir, 'scripts', 'public-export.sh');
const readAllowlist = (source) => {
  const start = /^[ \t]*(?:declare[ \t]+-a[ \t]+)?ALLOWLIST=\(/m.exec(source);
  if (!start) return [];
  let body = '';
  for (const line of source.slice(start.index + start[0].length).split('\n')) {
    const code = line.replace(/(^|\s)#.*$/, '');
    const close = code.indexOf(')');
    if (close >= 0) return `${body} ${code.slice(0, close)}`.split(/\s+/)
      .map((e) => e.replace(/^(['"])(.*)\1$/, '$2').replace(/^\.\//, '').replace(/\/+$/, '')).filter(Boolean);
    body += ` ${code}`;
  }
  return [];
};
const allowlist = existsSync(exportScript) ? readAllowlist(readFileSync(exportScript, 'utf8')) : null;
if (allowlist?.length === 0) {
  console.error(`llms: ${exportScript} has no ALLOWLIST=( ... ) this script can read; has the export script changed?`);
  process.exit(1);
}
// The export writes CHANGELOG.md and copies public-repo/ to the public repository's root. Files are
// looked up in the working tree, but the export takes only committed files (git archive HEAD): in a
// clean checkout, as in CI, the two are the same.
const inPublicRepo = (file) => {
  if (file.split('/').includes('..')) return false; // outside the repository
  if (file === 'CHANGELOG.md' || existsSync(join(readmeDir, 'public-repo', file))) return true;
  if (!existsSync(join(readmeDir, file))) return false;
  return allowlist === null || allowlist.some((a) => file === a || file.startsWith(`${a}/`));
};
// A relative image points at the file itself in the public repository, so it shows on the page.
const fixImages = (part, page) => part.replace(IMAGE, (whole, start, target) => {
  if (/^[a-z]+:/i.test(target) || target.startsWith('#')) return whole;
  const file = target.replace(/[?#].*$/, '').replace(/^\.\//, '');
  if (!inPublicRepo(file)) problems.push(`${page}: shows ${file}, which the public repository does not have`);
  return `${start}${repoRaw}${file})`;
});
// A link to a heading (#x, README.md#x or ./README.md#x) points at the page holding it, any other
// relative link at the file in the public repository. Only [text](target) links are read, so a link
// with a title ([x](y "t")) or a reference definition ([x]: y) fails rather than go unchecked.
// A footnote ([^1]: note) is not a link and passes. The whole text is tested with code blanked out,
// so ^ means the start of a line and not the end of a code span.
const UNCHECKED_LINK = new RegExp(String.raw`\]\(${TARGET}[ \t]+["'(]|^ {0,3}\[(?!\^)[^\]\n]+\]:[ \t]*\S`, 'm');
// Any other "](" that does not start a readable target (a space, nested parentheses) fails too.
const UNREAD_LINK = new RegExp(String.raw`\]\((?!${TARGET}\))`);
const fixLinks = (text, page) => {
  const codeBlanked = splitCode(text).map((part, i) => (i % 2 ? part.replace(/[^\n]/g, ' ') : part)).join('');
  if (UNCHECKED_LINK.test(codeBlanked)) {
    problems.push(`${page}: has a link with a title or a reference definition, which this script does not check; write it as [text](target)`);
  } else if (UNREAD_LINK.test(codeBlanked)) {
    problems.push(`${page}: has a link whose target this script cannot read (a space, or parentheses nested more than one level); write it as [text](target)`);
  }
  return outsideCode(text, (part) => fixImages(part, page).replace(LINK, fixLink(page)));
};
const fixLink = (page) => (whole, link) => {
  if (/^[a-z]+:/i.test(link)) return whole;
  const target = link.startsWith(`${readmeName}#`) || link.startsWith(`./${readmeName}#`) ? link.slice(link.indexOf('#')) : link;
  if (target.startsWith('#')) {
    const index = anchors.get(target.slice(1));
    if (index === undefined) {
      problems.push(`${page}: link to ${target} matches no README heading`);
      return whole;
    }
    if (index === -1) return `](${base}md/guide/overview.md)`;
    const path = pagePath.get(sections[index]);
    return `](${path ? `${base}${path}` : `${repoBlob}README.md${target}`})`;
  }
  const file = target.replace(/[?#].*$/, '').replace(/^\.\//, '');
  if (!inPublicRepo(file)) problems.push(`${page}: links to ${file}, which the public repository does not have`);
  return `](${repoBlob}${target.replace(/^\.\//, '')})`;
};

const guideDir = join(site, 'md', 'guide');
rmSync(guideDir, { recursive: true, force: true });
mkdirSync(guideDir, { recursive: true });
const guides = [{ title: 'Overview', path: 'md/guide/overview.md' }];
writeFileSync(join(site, guides[0].path), `# Overview\n\n${fixLinks(intro.join('\n').trim(), 'overview')}\n`);
for (const section of kept) {
  const name = slug(section.title);
  let body = fixLinks(section.lines.join('\n').trim(), name);
  // Pages whose examples use the client made in "Log in" say where it comes from.
  if (login && pagePath.get(section) !== login && /\bclient\b[.)]/.test(body)) {
    body = `The examples use the \`client\` made in [Log in](${base}${login}).\n\n${body}`;
  }
  writeFileSync(join(site, pagePath.get(section)), `# ${section.title}\n\n${body}\n`);
  guides.push({ title: section.title, path: pagePath.get(section) });
}

// The reference: package pages, then the types, the models apart.
const ref = join(site, 'md', 'reference');
if (!existsSync(ref)) {
  console.error(`llms: ${ref} is missing; run the markdown doclet first (tools/reference.sh)`);
  process.exit(1);
}
const MODELS = 'co.astrada.client.model.';
const packages = [];
const classes = [];
const models = [];
for (const name of readdirSync(ref).filter((n) => n.endsWith('.md')).sort()) {
  const heading = /^# (\S+) (\S+)/.exec(readFileSync(join(ref, name), 'utf8'));
  if (!heading) {
    problems.push(`md/reference/${name}: no "# kind name" heading`);
    continue;
  }
  const entry = { title: heading[2], path: `md/reference/${name}` };
  if (heading[1] === 'package') packages.push(entry);
  else (heading[2].startsWith(MODELS) ? models : classes).push(entry);
}
for (const list of [packages, classes, models]) list.sort((a, b) => a.title.localeCompare(b.title));
if (guides.length < 2 || packages.length === 0 || classes.length === 0) {
  console.error(`llms: nothing to list (guides ${guides.length - 1}, packages ${packages.length}, classes ${classes.length}); has the README or doclet layout changed?`);
  process.exit(1);
}

const WRITTEN_LAST = new Set(['llms.txt', 'llms-full.txt']);
// Every link inside the markdown pages must resolve: relative ones next to the page, ones under
// the base URL inside the site.
(function check(dir) {
  for (const entry of readdirSync(dir, { withFileTypes: true })) {
    const path = join(dir, entry.name);
    if (entry.isDirectory()) { check(path); continue; }
    if (!entry.name.endsWith('.md')) continue;
    const text = splitCode(readFileSync(path, 'utf8')).filter((_, i) => i % 2 === 0);
    for (const m of text.flatMap((part) => [...part.matchAll(LINK)])) {
      const target = m[1].replace(/#.*$/, '');
      if (!target) continue;
      if (target.startsWith(base)) {
        // llms.txt and llms-full.txt are written after this check.
        const built = WRITTEN_LAST.has(target.slice(base.length)) || existsSync(join(site, target.slice(base.length)));
        if (!built) problems.push(`${path}: links to ${target}, which was not built`);
      } else if (!/^[a-z]+:/i.test(target) && !existsSync(normalize(join(dirname(path), target)))) {
        problems.push(`${path}: links to ${target}, which was not built`);
      }
    }
  }
})(join(site, 'md'));

const link = ({ title, path }, note) => `- [${title}](${base}${path})${note ? `: ${note}` : ''}`;
const llms = [
  `# ${coordinates}`,
  '',
  `> The Astrada Java SDK (\`${coordinates}\` on Maven Central, Java 11 or later) is the backend client for the Astrada API: one \`ApiClient\`, built with \`Astrada.builder()\`, for subaccounts, enrollment links, cards, card subscriptions and verifications, transactions and their messages, webhooks (\`WebhookVerifier\` verifies and parses a delivery), the Banking API and the sandbox simulations (\`client.sandbox()\`), with typed errors, retries and WireMock stubs for tests (the \`astrada-java-testing\` artifact). It has no card-enrollment methods: card enrollment happens in the browser with the Unified Enrollment SDK v2 or an enrollment link. An approved direct-API partner that sends card data through \`client.request\` has it pass through its own server, in its own PCI scope.`,
  '',
  `Every page below is markdown generated from the same sources as the HTML Javadoc at ${base} for version ${version} of the package.`,
  '',
  '## Guides',
  '',
  ...guides.map((g) => link(g)),
  '',
  '## API reference',
  '',
  ...packages.map((p) => link(p, 'every type of this package')),
  ...classes.map((c) => link(c)),
  '',
  '## Astrada documentation',
  '',
  '- [Astrada docs for AI agents](https://docs.astrada.co/llms.txt): the whole API documentation as an llms.txt index',
  '- [Backend SDKs](https://docs.astrada.co/docs/backend-sdks): how the TypeScript, Python and Java SDKs fit with the API',
  '',
  '## Optional',
  '',
  'The models (request bodies and responses), one page each:',
  '',
  ...models.map((m) => link(m)),
  '',
];
const pages = [];
for (const m of llms.join('\n').matchAll(/\]\((\S+?)\)/g)) {
  if (!m[1].startsWith(base)) continue;
  const path = m[1].slice(base.length);
  if (existsSync(join(site, path))) pages.push(path);
  else problems.push(`llms.txt: ${path} was not built`);
}
if (problems.length) {
  console.error(`llms: ${problems.length} broken links:\n  ${problems.slice(0, 50).join('\n  ')}`);
  process.exit(1);
}
// llms-full, split by area. Pages keep the order of llms.txt within an area and are packed into
// parts of at most `limit` bytes; a part is named after its area, with -2, -3 ... when the area
// needs more than one.
const limit = Number(process.env.LLMS_PART_LIMIT ?? 102400);
const room = limit - 200; // the title line each part starts with

const areaOf = (path) => {
  if (path.startsWith('md/guide/')) return 'guides';
  const name = path.replace(/^md\/reference\//, '').replace(/\.md$/, '');
  const pkg = /^co\.astrada\.client(?:\.([a-z]+))?(?:\.[A-Z]|$)/.exec(name)?.[1] ?? '';
  const type = /\.([A-Z]\w*)$/.exec(name)?.[1] ?? '';
  if ((pkg === 'api' || pkg === 'model') && /^(Bank|TransactionMatch)/.test(type)) return 'banking';
  if (pkg === 'sandbox' || (pkg === 'api' && type === 'SandboxApi')) return 'sandbox';
  if (pkg === 'api' || pkg === 'webhooks') return pkg;
  if (pkg === 'model') return 'models';
  return 'core';
};
const AREA_ORDER = ['guides', 'core', 'api', 'banking', 'sandbox', 'webhooks', 'models'];
const areas = new Map();
for (const path of pages) {
  const area = areaOf(path);
  if (!areas.has(area)) areas.set(area, []);
  areas.get(area).push(path);
}
const rank = (area) => (AREA_ORDER.includes(area) ? AREA_ORDER.indexOf(area) : AREA_ORDER.length);
const parts = [];
for (const area of [...areas.keys()].sort((a, b) => rank(a) - rank(b) || a.localeCompare(b))) {
  const chunks = [];
  const items = areas.get(area).flatMap((path) => {
    const head = `\n\n---\n\nSource: ${base}${path}`;
    const body = readFileSync(join(site, path), 'utf8');
    if (Buffer.byteLength(head + body) + 4 <= room) return [{ path, text: `${head}\n\n${body}` }];
    // A page over the limit (an API class with every call) is cut before its "## " headings, then
    // between lines, so that no part is over the limit. A fenced block is never cut: it is one unit
    // (a block longer than the limit stays whole and fails the over-limit check below).
    const units = [];
    let prose = '';
    const flush = () => {
      for (const line of prose.split(/(?<=\n)/)) if (line) units.push({ text: line, heading: line.startsWith('## ') });
      prose = '';
    };
    for (const [i, part] of splitCode(body).entries()) {
      if (i % 2 && /^ {0,3}(`{3,}|~{3,})/.test(part)) { flush(); units.push({ text: part, heading: false }); } else prose += part;
    }
    flush();
    const pieces = [];
    let piece = '';
    for (const unit of units) {
      if (piece && (unit.heading || Buffer.byteLength(head + piece + unit.text) + 40 > room)) { pieces.push(piece); piece = ''; }
      piece += unit.text;
    }
    if (piece) pieces.push(piece);
    return pieces.map((piece, i) => ({ path, text: `${head} (part ${i + 1} of ${pieces.length})\n\n${piece}` }));
  });
  // A part counts the pages it holds, not the pieces of a cut page.
  for (const { path, text } of items) {
    const last = chunks[chunks.length - 1];
    if (last && Buffer.byteLength(last.text) + Buffer.byteLength(text) <= room) {
      last.text += text;
      last.paths.add(path);
    } else chunks.push({ text, paths: new Set([path]) });
  }
  chunks.forEach((chunk, i) => {
    const name = `llms-full-${area}${chunks.length > 1 ? `-${i + 1}` : ''}.txt`;
    const text = `${llms[0]} (${area})\n${chunk.text}`;
    parts.push({ name, area, count: chunk.paths.size, text, bytes: Buffer.byteLength(text) });
  });
}
const tooBig = parts.filter((part) => part.bytes > limit);
if (tooBig.length) {
  console.error(`llms: ${tooBig.length} parts over the ${limit} byte limit:\n  ${tooBig.map((part) => `${part.name}: ${part.bytes} bytes`).join('\n  ')}`);
  process.exit(1);
}
const partLink = (part) => `- [${part.name}](${base}${part.name}): ${part.area}, ${part.count} pages, ${Math.round(part.bytes / 1024)} KB`;
llms.splice(llms.indexOf('## Optional'), 0, '## Full text in parts', '', 'The same pages as plain text, split by area so that each part fits a model context:', '', ...parts.map(partLink), '');
writeFileSync(join(site, 'llms.txt'), llms.join('\n'));
for (const part of parts) writeFileSync(join(site, part.name), part.text);
writeFileSync(join(site, 'llms-full.txt'), [
  `# ${coordinates}: full text`,
  '',
  `The full text of every page listed in ${base}llms.txt, in ${parts.length} parts of at most ${Math.round(limit / 1024)} KB each:`,
  '',
  ...parts.map(partLink),
  '',
].join('\n'));
console.log(`llms: ${guides.length} guide pages, ${packages.length} packages, ${classes.length} classes, ${models.length} models; ${pages.length} links checked; ${parts.length} full-text parts`);
for (const part of parts) console.log(`llms:   ${part.name} ${part.bytes} bytes`);
