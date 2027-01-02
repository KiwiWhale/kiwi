import {translate} from '@docusaurus/Translate';
import useBaseUrl from '@docusaurus/useBaseUrl';
import useDocusaurusContext from '@docusaurus/useDocusaurusContext';
import CodeBlock from '@theme/CodeBlock';
import {Fragment, type FormEvent, type ReactNode, useEffect, useRef, useState} from 'react';
import styles from './Demo.module.css';
import {type DemoId, samples, words} from './samples';

type Entry = {
  id: number;
  from: 'you' | 'bot';
  text: string;
  used?: string;
  poll?: boolean;
  private?: boolean;
};

type Words = ReturnType<typeof words>;

type SceneProps = {
  words: Words;
  /** Highlights the lines from the first one containing `from` to the next one containing `to`. */
  run: (from: string, to: string) => void;
};

function useLog(first: Omit<Entry, 'id'>[]) {
  const next = useRef(first.length);
  const [log, setLog] = useState<Entry[]>(() => first.map((entry, id) => ({ ...entry, id })));
  const add = (...entries: Omit<Entry, 'id'>[]) => {
    const added = entries.map((entry) => ({ ...entry, id: next.current++ }));
    setLog((old) => [...old, ...added].slice(-4));
  };
  return [log, add] as const;
}

function Message({ entry, children }: { entry: Entry; children?: ReactNode }) {
  const logo = useBaseUrl('img/logo.svg');
  const you = translate({ id: 'demo.you', message: 'you' });
  return (
    <li className={styles.message}>
      {entry.from === 'bot' ? (
        <img className={styles.avatar} src={logo} alt="" />
      ) : (
        <span className={styles.avatar} aria-hidden="true" />
      )}
      <div>
        <div className={styles.author}>
          <strong>{entry.from === 'bot' ? 'kiwi' : you}</strong>
          {entry.from === 'bot' && <span className={styles.botTag}>bot</span>}
          {entry.used && <span className={styles.used}>{entry.used}</span>}
        </div>
        <div>{entry.text}</div>
        {children}
        {entry.private && (
          <div className={styles.private}>{translate({ id: 'demo.private', message: 'Only you can see this' })}</div>
        )}
      </div>
    </li>
  );
}

const send = () => translate({ id: 'demo.send', message: 'Send' });

function CommandScene({ run }: SceneProps) {
  const [count, setCount] = useState(3);
  const [log, add] = useLog([{ from: 'bot', text: '4, 1, 6', used: '/roll count: 3' }]);

  const roll = (event: FormEvent) => {
    event.preventDefault();
    const result = Array.from({ length: count }, () => 1 + Math.floor(Math.random() * 6)).join(', ');
    add({ from: 'bot', text: result, used: `/roll count: ${count}` });
    run('@Command', 'joinToString');
  };

  return (
    <>
      <ol className={styles.log} aria-live="polite">
        {log.map((entry) => (
          <Message key={entry.id} entry={entry} />
        ))}
      </ol>
      <form className={styles.composer} onSubmit={roll}>
        <span className={styles.typed}>/roll count:</span>
        <input
          className={styles.number}
          type="number"
          min={1}
          max={10}
          value={count}
          aria-label="count"
          onChange={(e) => setCount(Math.min(10, Math.max(1, Number(e.target.value) || 1)))}
        />
        <button type="submit" className={styles.send}>{send()}</button>
      </form>
    </>
  );
}

function ButtonScene({ words: w, run }: SceneProps) {
  const poll: Omit<Entry, 'id'> = { from: 'bot', text: w.question, used: '/poll', poll: true };
  const [log, add] = useLog([poll]);
  const votes = useRef<Record<string, number>>({});

  const vote = (choice: string) => {
    votes.current[choice] = (votes.current[choice] ?? 0) + 1;
    add({ from: 'bot', text: `${w.voted}${choice} (${votes.current[choice]})`, private: true });
    run('@Button', 'context.reply');
  };

  return (
    <>
      <ol className={styles.log} aria-live="polite">
        {log.map((entry) => (
          <Message key={entry.id} entry={entry}>
            {entry.poll && (
              <div className={styles.row}>
                <button type="button" className={styles.yes} onClick={() => vote(w.yes)}>{w.yes}</button>
                <button type="button" className={styles.no} onClick={() => vote(w.no)}>{w.no}</button>
              </div>
            )}
          </Message>
        ))}
      </ol>
      <form
        className={styles.composer}
        onSubmit={(event) => {
          event.preventDefault();
          add(poll);
          run('@Command', 'ButtonStyle.DANGER');
        }}>
        <span className={styles.typed}>/poll</span>
        <button type="submit" className={styles.send}>{send()}</button>
      </form>
    </>
  );
}

function ModalScene({ words: w, run }: SceneProps) {
  const [open, setOpen] = useState(true);
  const [title, setTitle] = useState('');
  const [log, add] = useLog([]);
  const example = translate({ id: 'demo.example', message: 'The bot is too friendly' });

  return (
    <>
      <ol className={styles.log} aria-live="polite">
        {log.map((entry) => (
          <Message key={entry.id} entry={entry} />
        ))}
      </ol>
      {open && (
        <form
          className={styles.modal}
          onSubmit={(event) => {
            event.preventDefault();
            add({ from: 'bot', text: w.received + (title.trim() || example) });
            setOpen(false);
            setTitle('');
            run('@Modal', 'fun submitted');
          }}>
          <strong>{w.report}</strong>
          <label>
            {w.field}
            <input value={title} maxLength={60} placeholder={example} onChange={(e) => setTitle(e.target.value)} />
          </label>
          <button type="submit" className={styles.send}>
            {translate({ id: 'demo.submit', message: 'Submit' })}
          </button>
        </form>
      )}
      <form
        className={styles.composer}
        onSubmit={(event) => {
          event.preventDefault();
          setOpen(true);
          run('@Command', 'short(');
        }}>
        <span className={styles.typed}>/report</span>
        <button type="submit" className={styles.send}>{send()}</button>
      </form>
    </>
  );
}

function EventScene({ run }: SceneProps) {
  const [draft, setDraft] = useState('!kiwi');
  const [log, add] = useLog([
    { from: 'you', text: '!kiwi' },
    { from: 'bot', text: '🥝' },
  ]);

  return (
    <>
      <ol className={styles.log} aria-live="polite">
        {log.map((entry) => (
          <Message key={entry.id} entry={entry} />
        ))}
      </ol>
      <form
        className={styles.composer}
        onSubmit={(event) => {
          event.preventDefault();
          if (!draft.trim()) return;
          if (draft === '!kiwi') add({ from: 'you', text: draft }, { from: 'bot', text: '🥝' });
          else add({ from: 'you', text: draft });
          run('@Subscribe', 'client.send');
        }}>
        <input
          className={styles.text}
          value={draft}
          maxLength={60}
          aria-label={translate({ id: 'demo.message', message: 'Message' })}
          onChange={(e) => setDraft(e.target.value)}
        />
        <button type="submit" className={styles.send}>{send()}</button>
      </form>
    </>
  );
}

function AutocompleteScene({ words: w, run }: SceneProps) {
  const [draft, setDraft] = useState('');
  const [log, add] = useLog([{ from: 'bot', text: `🍽️ ${w.fruits[2]}`, used: `/fruit name: ${w.fruits[2]}` }]);
  const matches = w.fruits.filter((fruit) => fruit.startsWith(draft.trim().toLowerCase()));

  const pick = (fruit: string) => {
    add({ from: 'bot', text: `🍽️ ${fruit}`, used: `/fruit name: ${fruit}` });
    setDraft('');
    run('@Command', 'fun fruit');
  };

  return (
    <>
      <ol className={styles.log} aria-live="polite">
        {log.map((entry) => (
          <Message key={entry.id} entry={entry} />
        ))}
      </ol>
      {matches.length > 0 && (
        <ul className={styles.suggestions} aria-label={translate({ id: 'demo.suggestions', message: 'Suggestions' })}>
          {matches.map((fruit) => (
            <li key={fruit}>
              <button type="button" onClick={() => pick(fruit)}>{fruit}</button>
            </li>
          ))}
        </ul>
      )}
      <form
        className={styles.composer}
        onSubmit={(event) => {
          event.preventDefault();
          if (matches.length > 0) pick(matches[0]);
        }}>
        <span className={styles.typed}>/fruit name:</span>
        <input
          className={styles.text}
          value={draft}
          maxLength={20}
          aria-label="name"
          placeholder={translate({ id: 'demo.type', message: 'type here' })}
          onChange={(e) => {
            setDraft(e.target.value);
            run('@Autocomplete', 'fun suggest');
          }}
        />
        <button type="submit" className={styles.send}>{send()}</button>
      </form>
    </>
  );
}

function SelectScene({ words: w, run }: SceneProps) {
  const [chosen, setChosen] = useState('');

  return (
    <>
      <ol className={styles.log} aria-live="polite">
        <Message entry={{ id: 0, from: 'bot', used: '/color', text: chosen ? w.chose + chosen : w.colorQuestion }}>
          {!chosen && (
            <select
              className={styles.select}
              aria-label={w.colorQuestion}
              value=""
              onChange={(e) => {
                setChosen(e.target.value);
                run('@Select', 'context.update');
              }}>
              <option value="" disabled>…</option>
              <option>{w.green}</option>
              <option>{w.brown}</option>
            </select>
          )}
        </Message>
      </ol>
      <form
        className={styles.composer}
        onSubmit={(event) => {
          event.preventDefault();
          setChosen('');
          run('@Command', `option("${w.brown}")`);
        }}>
        <span className={styles.typed}>/color</span>
        <button type="submit" className={styles.send}>{send()}</button>
      </form>
    </>
  );
}

function ConfirmScene({ words: w, run }: SceneProps) {
  const [answer, setAnswer] = useState<'asking' | 'yes' | 'no'>('asking');

  const decide = (yes: boolean) => {
    setAnswer(yes ? 'yes' : 'no');
    if (yes) run('val deleted', 'context.reply');
    else run('context.confirm', 'context.confirm');
  };

  return (
    <>
      <ol className={styles.log} aria-live="polite">
        <Message entry={{ id: 0, from: 'bot', used: '/clear count: 20', text: w.clearAsk('20') }}>
          {answer === 'asking' && (
            <div className={styles.row}>
              <button type="button" className={styles.no} onClick={() => decide(true)}>Confirm</button>
              <button type="button" className={styles.plain} onClick={() => decide(false)}>Cancel</button>
            </div>
          )}
        </Message>
        {answer === 'yes' && <Message entry={{ id: 1, from: 'bot', text: w.cleared('20') }} />}
      </ol>
      <form
        className={styles.composer}
        onSubmit={(event) => {
          event.preventDefault();
          setAnswer('asking');
          run('context.confirm', 'context.confirm');
        }}>
        <span className={styles.typed}>/clear count: 20</span>
        <button type="submit" className={styles.send}>{send()}</button>
      </form>
    </>
  );
}

const weekdays = () => [
  translate({ id: 'demo.mon', message: 'Monday' }),
  translate({ id: 'demo.tue', message: 'Tuesday' }),
  translate({ id: 'demo.wed', message: 'Wednesday' }),
  translate({ id: 'demo.thu', message: 'Thursday' }),
  translate({ id: 'demo.fri', message: 'Friday' }),
];

function CronScene({ words: w, run }: SceneProps) {
  const day = useRef(1);
  const [log, add] = useLog([{ from: 'bot', text: w.morning, used: `${weekdays()[0]} 09:00` }]);

  return (
    <>
      <ol className={styles.log} aria-live="polite">
        {log.map((entry) => (
          <Message key={entry.id} entry={entry} />
        ))}
      </ol>
      <form
        className={styles.composer}
        onSubmit={(event) => {
          event.preventDefault();
          add({ from: 'bot', text: w.morning, used: `${weekdays()[day.current % 5]} 09:00` });
          day.current += 1;
          run('@Cron', 'client.send');
        }}>
        <span className={styles.typed}>0 9 * * MON-FRI</span>
        <button type="submit" className={styles.send}>
          {translate({ id: 'demo.skip', message: 'Skip to next run' })}
        </button>
      </form>
    </>
  );
}

function ErrorScene({ words: w, run }: SceneProps) {
  const [coins, setCoins] = useState(10);
  const [log, add] = useLog([{ from: 'bot', text: w.need('30'), used: '/buy', private: true }]);

  const buy = (event: FormEvent) => {
    event.preventDefault();
    if (coins < 30) {
      add({ from: 'bot', text: w.need('30'), used: '/buy', private: true });
      run('@ExceptionHandler', 'fun broke');
    } else {
      setCoins(coins - 30);
      add({ from: 'bot', text: w.bought, used: '/buy' });
      run('@Command', 'return');
    }
  };

  return (
    <>
      <ol className={styles.log} aria-live="polite">
        {log.map((entry) => (
          <Message key={entry.id} entry={entry} />
        ))}
      </ol>
      <form className={styles.composer} onSubmit={buy}>
        <span className={styles.typed}>/buy</span>
        <span className={styles.wallet}>🪙 {coins}</span>
        <button type="button" className={styles.plain} onClick={() => setCoins((old) => Math.min(990, old + 10))}>
          +10
        </button>
        <button type="submit" className={styles.send}>{send()}</button>
      </form>
    </>
  );
}

function LanguageScene({ run }: SceneProps) {
  const korean = useDocusaurusContext().i18n.currentLocale === 'ko';
  const greetings = { en: 'Hello, mina!', ko: 'mina님, 안녕하세요!' };
  const [language, setLanguage] = useState<keyof typeof greetings>(korean ? 'ko' : 'en');
  const [log, add] = useLog([{ from: 'bot', text: greetings[korean ? 'ko' : 'en'], used: '/greet' }]);

  return (
    <>
      <ol className={styles.log} aria-live="polite">
        {log.map((entry) => (
          <Message key={entry.id} entry={entry} />
        ))}
      </ol>
      <form
        className={styles.composer}
        onSubmit={(event) => {
          event.preventDefault();
          add({ from: 'bot', text: greetings[language], used: '/greet' });
          run('@Command', 'context.t(');
        }}>
        <span className={styles.typed}>/greet</span>
        <select
          className={styles.select}
          value={language}
          aria-label={translate({ id: 'demo.appLanguage', message: 'Discord language' })}
          onChange={(e) => setLanguage(e.target.value as keyof typeof greetings)}>
          <option value="en">English</option>
          <option value="ko">한국어</option>
        </select>
        <button type="submit" className={styles.send}>{send()}</button>
      </form>
    </>
  );
}

function FormScene({ words: w, run }: SceneProps) {
  const [open, setOpen] = useState(true);
  const [title, setTitle] = useState('');
  const [log, add] = useLog([]);

  return (
    <>
      <ol className={styles.log} aria-live="polite">
        {log.map((entry) => (
          <Message key={entry.id} entry={entry} />
        ))}
      </ol>
      {open && (
        <form
          className={styles.modal}
          onSubmit={(event) => {
            event.preventDefault();
            add({ from: 'bot', text: w.received + (title.trim() || w.bugExample), used: '/bug' });
            setOpen(false);
            setTitle('');
            run('context.form', 'context.reply');
          }}>
          <strong>{w.bug}</strong>
          <label>
            {w.field}
            <input value={title} maxLength={60} placeholder={w.bugExample} onChange={(e) => setTitle(e.target.value)} />
          </label>
          <label>
            {w.steps}
            <input maxLength={100} />
          </label>
          <button type="submit" className={styles.send}>
            {translate({ id: 'demo.submit', message: 'Submit' })}
          </button>
        </form>
      )}
      <form
        className={styles.composer}
        onSubmit={(event) => {
          event.preventDefault();
          setOpen(true);
          run('data class', ')');
        }}>
        <span className={styles.typed}>/bug</span>
        <button type="submit" className={styles.send}>{send()}</button>
      </form>
    </>
  );
}

function AskScene({ words: w, run }: SceneProps) {
  const [draft, setDraft] = useState('');
  const [waiting, setWaiting] = useState(true);
  const [log, add] = useLog([{ from: 'bot', text: w.ageAsk, used: '/age' }]);

  return (
    <>
      <ol className={styles.log} aria-live="polite">
        {log.map((entry) => (
          <Message key={entry.id} entry={entry} />
        ))}
      </ol>
      <form
        className={styles.composer}
        onSubmit={(event) => {
          event.preventDefault();
          const said = draft.trim();
          setDraft('');
          if (!waiting) {
            add({ from: 'bot', text: w.ageAsk, used: '/age' });
            setWaiting(true);
            run('context.ask', '?: return');
          } else if (/^\d{1,3}$/.test(said)) {
            add({ from: 'you', text: said }, { from: 'bot', text: w.ageDone(said) });
            setWaiting(false);
            run('context.reply', 'context.reply');
          } else if (said) {
            add({ from: 'you', text: said }, { from: 'bot', text: w.ageRetry });
            run('toIntOrNull', 'toIntOrNull');
          }
        }}>
        {waiting ? (
          <input
            className={styles.text}
            value={draft}
            maxLength={20}
            placeholder="20"
            aria-label={translate({ id: 'demo.message', message: 'Message' })}
            onChange={(e) => setDraft(e.target.value)}
          />
        ) : (
          <span className={styles.typed}>/age</span>
        )}
        <button type="submit" className={styles.send}>{send()}</button>
      </form>
    </>
  );
}

function RoleScene({ words: w, run }: SceneProps) {
  const [has, setHas] = useState(false);
  const [log, add] = useLog([{ from: 'bot', text: w.rolePanel, used: '/news', poll: true }]);

  const toggle = () => {
    add({ from: 'bot', text: has ? w.roleRemoved : w.roleAdded, private: true });
    setHas(!has);
    if (has) run('client.removeRole', 'client.removeRole');
    else run('client.addRole', 'client.addRole');
  };

  return (
    <ol className={styles.log} aria-live="polite">
      {log.map((entry) => (
        <Message key={entry.id} entry={entry}>
          {entry.poll && (
            <div className={styles.row}>
              <button type="button" className={styles.yes} onClick={toggle}>{w.roleName}</button>
            </div>
          )}
        </Message>
      ))}
    </ol>
  );
}

function TestScene({ words: w, run }: SceneProps) {
  const korean = useDocusaurusContext().i18n.currentLocale === 'ko';
  const [runs, setRuns] = useState(0);

  return (
    <>
      <pre className={styles.terminal} aria-live="polite">
        {runs === 0 ? '$ ./gradlew test' : `$ ./gradlew test\n✓ CounterTest > ${w.testName}\n✓ CounterTest > ${korean ? 'ping에 답한다' : 'answers ping'}\n✓ CounterTest > ${korean ? '하루에 한 번만' : 'pays once a day'}\n\n3 passed`}
      </pre>
      <form
        className={styles.composer}
        onSubmit={(event) => {
          event.preventDefault();
          setRuns(runs + 1);
          run('click("counter:add")', 'assertEquals');
        }}>
        <span className={styles.typed}>./gradlew test</span>
        <button type="submit" className={styles.send}>
          {translate({ id: 'demo.runTests', message: 'Run' })}
        </button>
      </form>
    </>
  );
}

const scenes: Record<DemoId, (props: SceneProps) => ReactNode> = {
  command: CommandScene,
  autocomplete: AutocompleteScene,
  button: ButtonScene,
  select: SelectScene,
  modal: ModalScene,
  confirm: ConfirmScene,
  event: EventScene,
  cron: CronScene,
  error: ErrorScene,
  language: LanguageScene,
  form: FormScene,
  ask: AskScene,
  role: RoleScene,
  test: TestScene,
};

const initial: Record<DemoId, [string, string]> = {
  command: ['@Command', 'joinToString'],
  button: ['@Command', 'ButtonStyle.DANGER'],
  modal: ['@Command', 'short('],
  event: ['@Subscribe', 'client.send'],
  autocomplete: ['@Autocomplete', 'fun suggest'],
  select: ['@Command', 'stringSelect'],
  confirm: ['context.confirm', 'context.confirm'],
  cron: ['@Cron', 'client.send'],
  error: ['@ExceptionHandler', 'fun broke'],
  language: ['@Command', 'context.t('],
  form: ['context.form', 'context.reply'],
  ask: ['context.ask', '?: return'],
  role: ['@Button', 'client.addRole'],
  test: ['click("counter:add")', 'assertEquals'],
};

function lines(code: string, [from, to]: [string, string]) {
  const all = code.split('\n');
  const start = all.findIndex((line) => line.includes(from));
  const end = all.findIndex((line, i) => i >= start && line.includes(to));
  return `{${start + 1}-${end + 1}}`;
}

export default function Demo(): ReactNode {
  const korean = useDocusaurusContext().i18n.currentLocale === 'ko';
  const [tab, setTab] = useState<DemoId>('command');
  const [active, setActive] = useState<[string, string]>(initial.command);

  const rail = useRef<HTMLDivElement>(null);
  const { file, code } = samples(korean)[tab];

  // On a narrow screen the examples are one scrolling row: keep the chosen one in view without moving the page.
  useEffect(() => {
    const row = rail.current;
    const chosen = row?.querySelector<HTMLElement>('[aria-selected="true"]');
    if (row && chosen) {
      row.scrollTo({ left: chosen.offsetLeft - (row.clientWidth - chosen.offsetWidth) / 2, behavior: 'smooth' });
    }
  }, [tab]);
  const Scene = scenes[tab];
  const tabs: [DemoId, string][] = [
    ['command', translate({ id: 'demo.command', message: 'Slash command' })],
    ['autocomplete', translate({ id: 'demo.autocomplete', message: 'Autocomplete' })],
    ['button', translate({ id: 'demo.button', message: 'Buttons' })],
    ['select', translate({ id: 'demo.select', message: 'Select menu' })],
    ['modal', translate({ id: 'demo.modal', message: 'Modal' })],
    ['form', translate({ id: 'demo.form', message: 'Forms' })],
    ['ask', translate({ id: 'demo.ask', message: 'Ask and wait' })],
    ['role', translate({ id: 'demo.role', message: 'Role button' })],
    ['confirm', translate({ id: 'demo.confirm', message: 'Confirm' })],
    ['event', translate({ id: 'demo.event', message: 'Event' })],
    ['cron', translate({ id: 'demo.cron', message: 'Schedule' })],
    ['error', translate({ id: 'demo.error', message: 'Errors' })],
    ['language', translate({ id: 'demo.language', message: 'Languages' })],
    ['test', translate({ id: 'demo.test', message: 'Tests' })],
  ];
  const groups: Partial<Record<DemoId, string>> = {
    command: translate({ id: 'demo.group.commands', message: 'Commands' }),
    button: translate({ id: 'demo.group.components', message: 'Components' }),
    event: translate({ id: 'demo.group.automation', message: 'Automation' }),
    error: translate({ id: 'demo.group.running', message: 'Keeping it running' }),
  };

  return (
    <div className={styles.demo}>
      <div
        ref={rail}
        className={styles.tabs}
        role="tablist"
        aria-label={translate({ id: 'demo.examples', message: 'Examples' })}>
        {tabs.map(([id, label]) => (
          <Fragment key={id}>
            {groups[id] && <span className={styles.group} role="presentation">{groups[id]}</span>}
            <button
              type="button"
              role="tab"
              aria-selected={tab === id}
              className={styles.tab}
              onClick={() => {
                setTab(id);
                setActive(initial[id]);
              }}>
              {label}
            </button>
          </Fragment>
        ))}
      </div>
      <div className={styles.code}>
        <CodeBlock language="kotlin" title={file} metastring={lines(code, active)}>
          {code}
        </CodeBlock>
      </div>
      <section className={styles.chat} aria-label={translate({ id: 'demo.chat', message: 'Chat preview' })}>
          <div className={styles.channel}># general</div>
          {tab === 'ask' && (
            <p className={styles.note}>
              {translate({ id: 'demo.intent', message: 'Enable MESSAGE_CONTENT intent in Developer Portal.' })}
            </p>
          )}
          {tab === 'event' && (
            <p className={styles.note}>
              {translate({
                id: 'demo.intent',
                message: 'Enable MESSAGE_CONTENT intent in Developer Portal.',
              })}
            </p>
          )}
          <Scene
            key={tab}
            words={words(korean)}
            run={(from, to) => setActive([from, to])}
          />
        </section>
    </div>
  );
}
