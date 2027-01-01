/*
 * Not a Kotlin compiler: it reads the declarations of the examples and draws what kiwi would show.
 */

export class Problem extends Error {
  constructor(readonly key: string, readonly detail = '') {
    super(key);
  }
}

const STRING = String.raw`"((?:[^"\\]|\\.)*)"`;
const unescape = (text: string) => text.replace(/\\(["\\$])/g, '$1').replace(/\\n/g, '\n');

function first(code: string, pattern: string): string | undefined {
  const found = code.match(new RegExp(pattern));
  return found ? unescape(found[1]) : undefined;
}

/** The text between the bracket at `from` and the one that closes it. */
function inside(code: string, from: number): string {
  const open = code[from];
  const close = open === '(' ? ')' : '}';
  let depth = 0;
  let quoted = false;
  for (let i = from; i < code.length; i++) {
    const c = code[i];
    if (quoted) {
      if (c === '\\') i++;
      else if (c === '"') quoted = false;
    } else if (c === '"') quoted = true;
    else if (c === open) depth++;
    else if (c === close && --depth === 0) return code.slice(from + 1, i);
  }
  throw new Problem('bracket');
}

/** Splits at the commas that aren't inside brackets or text. */
function commas(code: string): string[] {
  const parts = [''];
  let depth = 0;
  let quoted = false;
  for (let i = 0; i < code.length; i++) {
    const c = code[i];
    if (quoted) {
      if (c === '\\') parts[parts.length - 1] += code[i++];
      else if (c === '"') quoted = false;
    } else if (c === '"') quoted = true;
    else if ('([{'.includes(c)) depth++;
    else if (')]}'.includes(c)) depth--;
    else if (c === ',' && depth === 0) {
      parts.push('');
      continue;
    }
    parts[parts.length - 1] += code[i] ?? '';
  }
  return parts.map((part) => part.trim()).filter(Boolean);
}

export type Scope = Record<string, string>;

/** Fills `$name` and `${a.name}` in a Kotlin string from the values by name. */
export function template(text: string, scope: Scope): string {
  return text.replace(/\$\{([^}]*)\}|\$([A-Za-z_]\w*)/g, (all, expression?: string, name?: string) => {
    const key = (name ?? expression!.split('?:')[0]).trim().split(/\??\./).filter((part) => !['name', 'username', 'displayName'].includes(part)).pop()!;
    return scope[key] ?? all;
  });
}

/** A Kotlin expression that ends up as text: a string, or a property such as `report.title`. */
function expression(source: string, scope: Scope): string {
  const literal = source.match(new RegExp(`^${STRING}$`));
  return template(literal ? unescape(literal[1]) : '${' + source + '}', scope);
}

const words = (name: string) => {
  const spaced = name.replace(/_/g, ' ').replace(/([a-z0-9])(?=[A-Z])/g, '$1 ').toLowerCase();
  return spaced.charAt(0).toUpperCase() + spaced.slice(1);
};

export type Input = {
  name: string;
  label: string;
  type: 'text' | 'number' | 'checkbox' | 'choice' | 'user' | 'role' | 'channel' | 'file';
  long: boolean;
  required: boolean;
  placeholder: string;
  value: string;
  options: {value: string; label: string}[];
};

const types: Record<string, Input['type']> = {
  String: 'text', Int: 'number', Long: 'number', Double: 'number', Boolean: 'checkbox',
  User: 'user', Role: 'role', Channel: 'channel', Attachment: 'file',
};

function hint(korean: boolean, label: string, required: boolean): string {
  if (korean) {
    const last = label.charCodeAt(label.length - 1);
    let text = `${label} 입력`;
    if (/[요까]$/.test(label)) text = '여기에 입력해 주세요';
    else if (last >= 0xac00 && last <= 0xd7a3) text = `${label}${(last - 0xac00) % 28 ? '을' : '를'} 입력해 주세요`;
    return required ? text : `${text} (선택)`;
  }
  const named = /^.[A-Z]/.test(label) ? label : label.charAt(0).toLowerCase() + label.slice(1);
  return required ? `Enter ${named}` : `Enter ${named} (optional)`;
}

export type Reply = {text?: string; title?: string; fields?: [string, string][]};
export type Form = {command: string; title: string; inputs: Input[]; reply: (answers: Scope) => Reply};

export function readForm(code: string, korean: boolean, user: Scope): Form {
  const enums: Record<string, string[]> = {};
  for (const found of code.matchAll(/enum class (\w+)\s*\{([^}]*)\}/g)) {
    enums[found[1]] = commas(found[2]);
  }
  const declaration = code.search(/data class \w+\s*\(/);
  if (declaration < 0) throw new Problem('class');
  const parameters = commas(inside(code, code.indexOf('(', declaration)));
  if (parameters.length < 1 || parameters.length > 5) throw new Problem('count', String(parameters.length));

  const inputs = parameters.map((parameter): Input => {
    const found = parameter.match(/\bval\s+(\w+)\s*:\s*(\w+)\s*(\?)?\s*(=[\s\S]*)?$/);
    if (!found) throw new Problem('property', parameter);
    const [, name, kind, nullable, fallback] = found;
    const before = parameter.slice(0, found.index);
    const field = before.indexOf('@Field');
    const args = field < 0 ? [] : commas(inside(before, before.indexOf('(', field)));
    const named = (key: string) => first(args.join(','), `\\b${key}\\s*=\\s*${STRING}`);
    const label = (args[0]?.startsWith('"') ? first(args[0], STRING) : named('label')) || words(name);
    const type = enums[kind] ? 'choice' : types[kind];
    if (!type) throw new Problem('type', kind);
    const required = !nullable && !fallback;
    const prefill = first(before, `@Default\\(\\s*${STRING}`);
    if (prefill !== undefined && type !== 'text' && type !== 'number') throw new Problem('default', name);
    return {
      name,
      label,
      type,
      required,
      long: args.some((arg) => /^long\s*=\s*true$/.test(arg)),
      placeholder: first(before, `@Placeholder\\(\\s*${STRING}`) || named('placeholder') || hint(korean, label, required),
      value: (prefill ?? '').replace(/\{(name|username|id)\}/g, (_, key: string) => user[key]),
      options: (enums[kind] ?? []).map((value) => ({value, label: words(value.toLowerCase())})),
    };
  });

  const title = first(code, `form<\\w+>\\(\\s*${STRING}`);
  if (title === undefined) throw new Problem('form');

  return {
    command: first(code, `@Command\\(\\s*${STRING}`) ?? 'command',
    title,
    inputs,
    reply: (answers) => {
      const embed = code.search(/embed\s*\{/);
      if (embed >= 0) {
        const body = inside(code, code.indexOf('{', embed));
        const titled = body.match(/\btitle\s*=\s*(.+)/);
        const fields: [string, string][] = [...body.matchAll(/field\s*\((.*)\)\s*$/gm)].map((line) => {
          const [name, value] = commas(line[1]);
          return [expression(name, answers), expression(value, answers)];
        });
        return {title: titled && expression(titled[1].trim(), answers), fields} as Reply;
      }
      const reply = code.match(new RegExp(`reply\\(\\s*${STRING}`));
      return {text: reply ? template(unescape(reply[1]), answers) : ''};
    },
  };
}

export type Panel = {title: string; fields: (scope: Scope) => [string, string][]; every: string};

export function readPanel(code: string): Panel {
  const at = code.match(new RegExp(`@Panel\\(\\s*${STRING}(?:\\s*,\\s*every\\s*=\\s*${STRING})?`));
  if (!at) throw new Problem('panel');
  const [, name, every = ''] = at;
  const duration = every.match(/^(\d+)(ms|s|m|h|d)$/);
  if (every && (!duration || duration[2] === 'ms' || (duration[2] === 's' && +duration[1] < 5))) {
    throw new Problem('every', every);
  }
  const shown = first(code, `panels\\.show\\(\\s*${STRING}`);
  if (shown !== undefined && shown !== name) throw new Problem('unknownPanel', shown);
  return {
    every,
    title: first(code, `\\btitle\\s*=\\s*${STRING}`) ?? '',
    fields: (scope) =>
      [...code.matchAll(/\bfield\s*\((.*)\)\s*$/gm)].map((line) => {
        const [label, value] = commas(line[1]);
        return [expression(label, scope), expression(value, scope)];
      }),
  };
}

export type Poll = {
  command: string;
  text: string;
  buttons: {id: string; label: string; style: string; press: (user: Scope) => string}[];
};

export function readPoll(code: string): Poll {
  const buttons = [...code.matchAll(/\bbutton\s*\((.*)\)\s*$/gm)]
    .filter((line) => line[1].trim().startsWith('"'))
    .map((line) => {
      const args = commas(line[1]);
      const id = first(args[0], STRING)!;
      const handler = code.match(new RegExp(`@Button\\("${id.replace(/\W/g, '\\$&')}"\\)[^\\n]*\\n\\s*(?:suspend )?fun[^\\n]*=\\s*${STRING}`));
      if (!handler) throw new Problem('handler', id);
      return {
        id,
        label: first(args[1] ?? '', STRING) ?? '',
        style: args[2]?.match(/ButtonStyle\.(\w+)/)?.[1] ?? 'PRIMARY',
        press: (user: Scope) => template(unescape(handler[1]), user),
      };
    });
  if (!buttons.length) throw new Problem('button');
  return {
    command: first(code, `@Command\\(\\s*${STRING}`) ?? 'command',
    text: first(code, `\\bcontent\\s*=\\s*${STRING}`) ?? '',
    buttons,
  };
}

export type Reminder = {answer: (scope: Scope) => string; message: (scope: Scope) => string; wait: string};

export function readReminder(code: string): Reminder {
  const after = code.match(/tasks\.after\(\s*\w+\.(seconds|minutes|hours|days)/);
  if (!after) throw new Problem('after');
  if (!/@Task\b/.test(code)) throw new Problem('task');
  const answer = first(code, `return\\s+${STRING}`) ?? '';
  const sent = code.match(/directMessage\(\s*userId\s*,\s*(.*)\)\s*$/m);
  if (!sent) throw new Problem('message');
  return {
    wait: after[1],
    answer: (scope) => template(answer, scope),
    message: (scope) => expression(sent[1].trim(), scope),
  };
}

export type Confirm = {command: string; question: string; yes: string; no: string; done: string};

export function readConfirm(code: string): Confirm {
  const at = code.match(/@Confirm\(/);
  if (!at) throw new Problem('confirm');
  const args = commas(inside(code, code.indexOf('(', at.index)));
  const named = (key: string) => first(args.join('\n'), `\\b${key}\\s*=\\s*${STRING}`);
  return {
    command: first(code, `@Command\\(\\s*${STRING}`) ?? 'command',
    question: first(args[0] ?? '', STRING) ?? '',
    yes: named('yes') ?? 'Confirm',
    no: named('no') ?? 'Cancel',
    done: first(code, `=\\s*${STRING}\\s*$`) ?? '',
  };
}

export type Counter = {command: string; label: string; step: number; content: (count: number) => string};

export function readCounter(code: string): Counter {
  const button = code.match(new RegExp(`\\bbutton\\(\\s*${STRING}\\s*,\\s*${STRING}`));
  if (!button) throw new Problem('button');
  const [, id, label] = button;
  if (!code.includes(`@Button("${id}")`)) throw new Problem('handler', id);
  const content = first(code, `\\bcontent\\s*=\\s*${STRING}`) ?? '';
  return {
    command: first(code, `@Command\\(\\s*${STRING}`) ?? 'command',
    label: unescape(label),
    step: Number(code.match(/increment\(\s*"[^"]*"\s*,\s*(\d+)/)?.[1] ?? 1),
    content: (count) => template(content, {count: String(count)}),
  };
}

export type Choices = {command: string; option: string; choices: string[]; min: number; max: number; number: string; reply: (scope: Scope) => string};

export function readChoices(code: string): Choices {
  const at = code.match(/@Choices\(/);
  if (!at) throw new Problem('choices');
  const open = code.indexOf('(', at.index);
  const choices = commas(inside(code, open)).map((part) => first(part, STRING) ?? part);
  const option = code.slice(open).match(/\)\s*(\w+)\s*:\s*String/)?.[1] ?? 'option';
  const range = code.match(/@Range\(\s*min\s*=\s*(\d+)\s*,\s*max\s*=\s*(\d+)\s*\)\s*(\w+)/);
  const reply = first(code, `=\\s*${STRING}\\s*$`) ?? '';
  return {
    command: first(code, `@Command\\(\\s*${STRING}`) ?? 'command',
    option,
    choices,
    min: Number(range?.[1] ?? 1),
    max: Number(range?.[2] ?? 10),
    number: range?.[3] ?? '',
    reply: (scope) => template(reply, scope),
  };
}

export type Cooldown = {command: string; seconds: number; reply: string};

export function readCooldown(code: string): Cooldown {
  const at = code.match(/@Cooldown\(\s*(\d+)\s*\)/);
  if (!at || Number(at[1]) < 1) throw new Problem('cooldown');
  return {
    command: first(code, `@Command\\(\\s*${STRING}`) ?? 'command',
    seconds: Number(at[1]),
    reply: first(code, `=\\s*${STRING}\\s*$`) ?? '',
  };
}

export type EmbedCard = {command: string; title: string; color: string; fields: [string, string][]};

export function readEmbed(code: string): EmbedCard {
  const at = code.search(/embed\s*\{/);
  if (at < 0) throw new Problem('embed');
  const body = inside(code, code.indexOf('{', at));
  const color = body.match(/\bcolor\s*=\s*0x([0-9a-fA-F]{6})/)?.[1];
  return {
    command: first(code, `@Command\\(\\s*${STRING}`) ?? 'command',
    title: first(body, `\\btitle\\s*=\\s*${STRING}`) ?? '',
    color: color ? `#${color}` : 'transparent',
    fields: [...body.matchAll(/\bfield\s*\((.*)\)\s*$/gm)].map((line) => {
      const [name, value] = commas(line[1]);
      return [expression(name, {}), expression(value, {})];
    }),
  };
}
