import Link from '@docusaurus/Link';
import useBaseUrl from '@docusaurus/useBaseUrl';
import useDocusaurusContext from '@docusaurus/useDocusaurusContext';
import Layout from '@theme/Layout';
import {type FormEvent, type ReactNode, useEffect, useState} from 'react';
import chat from '../components/Demo.module.css';
import Editor from '../components/Editor';
import {
  type Input,
  Problem,
  readChoices,
  readConfirm,
  readCooldown,
  readEmbed,
  readCounter,
  readForm,
  readPanel,
  readPoll,
  readReminder,
  type Reply,
  type Scope
} from '../components/playground';
import styles from './examples.module.css';

function words(korean: boolean) {
  return korean
    ? {
        title: '예제',
        lead: '코드를 고치고 실행해 보세요. 오른쪽 채팅이 그대로 바뀝니다.',
        note: '브라우저에서 Kotlin을 컴파일하지는 않고, 선언을 읽어서 화면을 만듭니다. @Placeholder와 @Default는 2.1.0부터 쓸 수 있습니다.',
        guide: '문서 보기',
        run: '실행',
        reset: '처음으로',
        edit: '코드 편집',
        you: '미나',
        send: '보내기',
        submit: '제출',
        cancel: '취소',
        pick: '선택하세요',
        privately: '나에게만 보입니다',
        edited: '(수정됨)',
        join: '새 서버에 초대',
        restart: '봇 재시작',
        restarted: '봇을 다시 켰습니다. 예약은 그대로입니다.',
        restartedCounter: '봇을 다시 켰습니다. 숫자는 그대로입니다.',
        wait: '잠깐만요. ',
        secondsLeft: '초 뒤에 다시 해 주세요.',
        skip: '시간 건너뛰기',
        water: '물 마시기',
        task: '보낼 내용',
        sections: {
          forms: ['폼: 클래스가 곧 모달', 'data class의 프로퍼티가 입력 칸이 되고, 채워진 객체로 돌아옵니다.'],
          pickers: ['사람과 역할 고르기', '타입을 User나 Role로 쓰면 선택 메뉴가 됩니다.'],
          panels: ['패널: 스스로 갱신되는 메시지', '한 번 올리면 같은 메시지를 계속 고칩니다.'],
          buttons: ['버튼', '버튼의 id와 같은 @Button 함수가 눌림을 받습니다.'],
          tasks: ['예약 작업: 재시작해도 유지', '나중에 할 일을 예약합니다. 봇을 다시 켜도 남아 있습니다.'],
          confirm: ['확인: 어노테이션 하나', '@Confirm을 붙이면 누른 사람이 동의해야 실행됩니다.'],
          counter: ['기억하는 버튼', 'Store에 저장한 값은 봇을 다시 켜도 남습니다.'],
          choices: ['선택지와 범위', '매개변수에 붙인 어노테이션이 디스코드의 옵션 규칙이 됩니다.'],
          cooldown: ['쿨다운', '한 번 더 보내면 남은 시간을 알려 줍니다.'],
          embed: ['임베드', 'embed를 반환하면 카드로 답합니다.'],
        },
        problems: {
          bracket: '괄호가 닫히지 않았어요',
          class: 'data class를 찾지 못했어요',
          count: '폼의 프로퍼티는 1~5개예요. 지금: ',
          property: '프로퍼티를 읽지 못했어요: ',
          type: '폼에 쓸 수 없는 타입이에요: ',
          default: '@Default는 텍스트와 숫자 칸에만 써요: ',
          form: 'context.form<…>("제목")이 필요해요',
          panel: '@Panel("이름")이 필요해요',
          every: 'every는 5s 이상이어야 해요: ',
          unknownPanel: '이 이름의 @Panel이 없어요: ',
          button: 'button("id", "이름")이 필요해요',
          handler: '이 버튼을 처리하는 @Button이 없어요: ',
          after: 'tasks.after(…)가 필요해요',
          task: '@Task 함수가 필요해요',
          message: 'client.directMessage(userId, …)가 필요해요',
          confirm: '@Confirm("질문")이 필요해요',
          choices: '@Choices(…)가 필요해요',
          cooldown: '@Cooldown은 1초 이상이어야 해요',
          embed: 'embed { … }가 필요해요',
        },
      }
    : {
        title: 'Examples',
        lead: 'Change the code and run it. The chat on the right follows.',
        note: 'Kotlin is not compiled in your browser: the page reads the declarations and draws them. @Placeholder and @Default arrive in 2.1.0.',
        guide: 'Read the guide',
        run: 'Run',
        reset: 'Reset',
        edit: 'Edit the code',
        you: 'mina',
        send: 'Send',
        submit: 'Submit',
        cancel: 'Cancel',
        pick: 'Choose one',
        privately: 'Only you can see this',
        edited: '(edited)',
        join: 'Add to a server',
        restart: 'Restart the bot',
        restarted: 'The bot is back. The reminder is still waiting.',
        restartedCounter: 'The bot is back. The number is still there.',
        wait: 'Try again in ',
        secondsLeft: ' s.',
        skip: 'Skip ahead',
        water: 'Drink water',
        task: 'What to send',
        sections: {
          forms: ['Forms: a class is the modal', 'Each property of a data class becomes an input, and you get the object back.'],
          pickers: ['Picking people and roles', 'Type a property as User or Role and it becomes a menu.'],
          panels: ['Panels: a message that stays current', 'Posted once, then edited in place.'],
          buttons: ['Buttons', 'The @Button function with the same id gets the click.'],
          tasks: ['Tasks: later, even after a restart', 'Schedule work for later. It is still there when the bot comes back.'],
          confirm: ['Confirm: one annotation', 'With @Confirm, the function runs only after the caller agrees.'],
          counter: ['A button that remembers', 'What goes into Store is still there after a restart.'],
          choices: ['Choices and ranges', 'Annotations on parameters become the option rules in Discord.'],
          cooldown: ['Cooldowns', 'Send it again and you are told how long to wait.'],
          embed: ['Embeds', 'Return an embed and the answer is a card.'],
        },
        problems: {
          bracket: 'A bracket is not closed',
          class: 'No data class found',
          count: 'A form has 1 to 5 properties. Now: ',
          property: "Can't read the property: ",
          type: "A form field can't be ",
          default: '@Default fills text and number inputs only: ',
          form: 'context.form<…>("Title") is missing',
          panel: '@Panel("name") is missing',
          every: 'every is 5s at least: ',
          unknownPanel: 'No @Panel named ',
          button: 'button("id", "label") is missing',
          handler: 'No @Button handles ',
          after: 'tasks.after(…) is missing',
          task: 'A @Task function is missing',
          message: 'client.directMessage(userId, …) is missing',
          confirm: '@Confirm("question") is missing',
          choices: '@Choices(…) is missing',
          cooldown: '@Cooldown needs 1 second at least',
          embed: 'embed { … } is missing',
        },
      };
}

type Words = ReturnType<typeof words>;
type SceneProps = {code: string; w: Words; korean: boolean};

const userOf = (w: Words): Scope => ({user: w.you, name: w.you, username: 'mina', id: '100'});

function Message({used, children}: {used?: string; children: ReactNode}) {
  const logo = useBaseUrl('img/logo.svg');
  return (
    <li className={chat.message}>
      <img className={chat.avatar} src={logo} alt="" />
      <div>
        <div className={chat.author}>
          <strong>kiwi</strong>
          <span className={chat.botTag}>bot</span>
          {used && <span className={chat.used}>{used}</span>}
        </div>
        {children}
      </div>
    </li>
  );
}

function Embed({title, fields}: {title?: string; fields?: [string, string][]}) {
  return (
    <div className={styles.embed}>
      {title && <strong>{title}</strong>}
      {fields?.map(([name, value], i) => (
        <div key={i}>
          <span>{name}</span>
          {value}
        </div>
      ))}
    </div>
  );
}

const members = ['mina', 'jun', 'sora'];
const roles = ['Mod', 'Member'];

function Control({input, w, value, onChange}: {input: Input; w: Words; value: string; onChange: (v: string) => void}) {
  const common = {required: input.required, value, placeholder: input.placeholder};
  if (input.type === 'checkbox') {
    return <input type="checkbox" checked={value === 'true'} onChange={(e) => onChange(String(e.target.checked))} />;
  }
  if (input.type === 'choice') {
    return (
      <span className={styles.radios}>
        {input.options.map((option) => (
          <label key={option.value}>
            <input
              type="radio"
              name={input.name}
              required={input.required}
              checked={value === option.value}
              onChange={() => onChange(option.value)}
            />
            {option.label}
          </label>
        ))}
      </span>
    );
  }
  if (input.type === 'user' || input.type === 'role' || input.type === 'channel') {
    const options = input.type === 'user' ? members : input.type === 'role' ? roles : ['general'];
    return (
      <select className={chat.select} required={input.required} value={value} onChange={(e) => onChange(e.target.value)}>
        <option value="">{w.pick}</option>
        {options.map((option) => <option key={option}>{option}</option>)}
      </select>
    );
  }
  if (input.type === 'file') return <input type="file" required={input.required} />;
  if (input.long) {
    return <textarea className={styles.area} rows={2} {...common} onChange={(e) => onChange(e.target.value)} />;
  }
  return (
    <input {...common} inputMode={input.type === 'number' ? 'numeric' : undefined} onChange={(e) => onChange(e.target.value)} />
  );
}

function FormScene({code, w, korean}: SceneProps) {
  const form = readForm(code, korean, userOf(w));
  const blank = () => Object.fromEntries(form.inputs.map((input) => [input.name, input.value]));
  const [open, setOpen] = useState(true);
  const [values, setValues] = useState<Scope>(blank);
  const [answer, setAnswer] = useState<Reply>();

  const submit = (event: FormEvent) => {
    event.preventDefault();
    const answers: Scope = {};
    for (const input of form.inputs) {
      // What kiwi does with an empty input: the property's default, or null.
      const fallback = code.match(new RegExp(`\\bval\\s+${input.name}\\s*:[^=,)]*=\\s*(?:\\w+\\.)?(\\w+)`))?.[1];
      answers[input.name] = values[input.name] || (input.type === 'checkbox' ? 'false' : (fallback ?? 'null'));
    }
    setAnswer(form.reply(answers));
    setOpen(false);
  };

  return (
    <>
      <ol className={chat.log} aria-live="polite">
        {answer && (
          <Message used={`/${form.command}`}>
            {answer.text ? <div>{answer.text}</div> : <Embed title={answer.title} fields={answer.fields} />}
            {/ephemeral\s*=\s*true/.test(code) && <div className={chat.private}>{w.privately}</div>}
          </Message>
        )}
      </ol>
      {open && (
        <form className={chat.modal} onSubmit={submit}>
          <strong>{form.title}</strong>
          {form.inputs.map((input) => {
            const Row = input.type === 'choice' ? 'div' : 'label';
            return (
            <Row key={input.name} className={styles.input}>
              <span>
                {input.label}
                {input.required && input.type !== 'checkbox' && <em className={styles.required}> *</em>}
              </span>
              <Control
                input={input}
                w={w}
                value={values[input.name] ?? ''}
                onChange={(value) => setValues((old) => ({...old, [input.name]: value}))}
              />
            </Row>
            );
          })}
          <div className={styles.actions}>
            <button type="button" className={styles.quiet} onClick={() => setOpen(false)}>{w.cancel}</button>
            <button type="submit" className={chat.send}>{w.submit}</button>
          </div>
        </form>
      )}
      <form
        className={chat.composer}
        onSubmit={(event) => {
          event.preventDefault();
          setValues(blank());
          setOpen(true);
        }}>
        <span className={chat.typed}>/{form.command}</span>
        <button type="submit" className={chat.send}>{w.send}</button>
      </form>
    </>
  );
}

function PanelScene({code, w}: SceneProps) {
  const panel = readPanel(code);
  const [servers, setServers] = useState(1);
  return (
    <>
      <ol className={chat.log} aria-live="polite">
        <Message used={servers > 1 ? w.edited : undefined}>
          <Embed title={panel.title} fields={panel.fields({guildCount: String(servers)})} />
        </Message>
      </ol>
      <div className={chat.composer}>
        <span className={chat.typed}>{panel.every && `every ${panel.every}`}</span>
        <button type="button" className={chat.send} onClick={() => setServers((old) => old + 1)}>{w.join}</button>
      </div>
    </>
  );
}

function PollScene({code, w}: SceneProps) {
  const poll = readPoll(code);
  const [answer, setAnswer] = useState('');
  return (
    <>
      <ol className={chat.log} aria-live="polite">
        <Message used={`/${poll.command}`}>
          <div>{poll.text}</div>
          <div className={chat.row}>
            {poll.buttons.map((button) => (
              <button
                key={button.id}
                type="button"
                className={styles[button.style.toLowerCase()]}
                onClick={() => setAnswer(button.press(userOf(w)))}>
                {button.label}
              </button>
            ))}
          </div>
        </Message>
        {answer && <Message><div>{answer}</div></Message>}
      </ol>
    </>
  );
}

function ReminderScene({code, w, korean}: SceneProps) {
  const reminder = readReminder(code);
  const [text, setText] = useState(w.water);
  const [state, setState] = useState<'asked' | 'restarted' | 'done'>('asked');
  const scope = {hours: '1', text};
  return (
    <>
      <ol className={chat.log} aria-live="polite">
        <Message used="/remind hours: 1">
          <div>{reminder.answer(scope)}</div>
        </Message>
        {state === 'restarted' && <li className={styles.notice}>{w.restarted}</li>}
        {state === 'done' && (
          <Message used="DM">
            <div>{reminder.message(scope)}</div>
          </Message>
        )}
      </ol>
      <label className={styles.typing}>
        {w.task}
        <input value={text} maxLength={60} onChange={(e) => { setText(e.target.value); setState('asked'); }} />
      </label>
      <div className={chat.composer}>
        <button type="button" className={styles.quiet} onClick={() => setState('restarted')}>{w.restart}</button>
        <button type="button" className={chat.send} onClick={() => setState('done')}>{w.skip} (1{korean ? '' : ' '}{korean ? ({seconds: '초', minutes: '분', hours: '시간', days: '일'} as Record<string, string>)[reminder.wait] : reminder.wait.slice(0, -1)})</button>
      </div>
    </>
  );
}

function ConfirmScene({code, w}: SceneProps) {
  const confirm = readConfirm(code);
  const [answer, setAnswer] = useState<'asked' | 'yes' | 'no'>('asked');
  return (
    <>
      <ol className={chat.log} aria-live="polite">
        <Message used={`/${confirm.command}`}>
          <div>{confirm.question}</div>
          {answer === 'asked' && (
            <div className={chat.row}>
              <button type="button" className={styles.danger} onClick={() => setAnswer('yes')}>{confirm.yes}</button>
              <button type="button" className={styles.secondary} onClick={() => setAnswer('no')}>{confirm.no}</button>
            </div>
          )}
        </Message>
        {answer === 'yes' && <Message><div>{confirm.done}</div></Message>}
      </ol>
      <div className={chat.composer}>
        <span className={chat.typed}>/{confirm.command}</span>
        <button type="button" className={chat.send} onClick={() => setAnswer('asked')}>{w.send}</button>
      </div>
    </>
  );
}

function CounterScene({code, w}: SceneProps) {
  const counter = readCounter(code);
  const [count, setCount] = useState(0);
  const [restarted, setRestarted] = useState(false);
  return (
    <>
      <ol className={chat.log} aria-live="polite">
        {restarted && <li className={styles.notice}>{w.restartedCounter}</li>}
        <Message used={`/${counter.command}`}>
          <div>{counter.content(count)}</div>
          <div className={chat.row}>
            <button
              type="button"
              className={styles.primary}
              onClick={() => { setCount((old) => old + counter.step); setRestarted(false); }}>
              {counter.label}
            </button>
          </div>
        </Message>
      </ol>
      <div className={chat.composer}>
        <button type="button" className={styles.quiet} onClick={() => setRestarted(true)}>{w.restart}</button>
      </div>
    </>
  );
}

function ChoicesScene({code, w}: SceneProps) {
  const command = readChoices(code);
  const [kind, setKind] = useState(command.choices[0] ?? '');
  const [count, setCount] = useState(command.min);
  const [answer, setAnswer] = useState('');
  return (
    <>
      <ol className={chat.log} aria-live="polite">
        {answer && <Message used={`/${command.command}`}><div>{answer}</div></Message>}
      </ol>
      <form
        className={chat.composer}
        onSubmit={(event) => {
          event.preventDefault();
          setAnswer(command.reply({[command.option]: kind, [command.number]: String(count)}));
        }}>
        <span className={chat.typed}>/{command.command}</span>
        <select className={chat.select} aria-label={command.option} value={kind} onChange={(e) => setKind(e.target.value)}>
          {command.choices.map((choice) => <option key={choice}>{choice}</option>)}
        </select>
        {command.number && (
          <input
            className={chat.number}
            type="number"
            aria-label={command.number}
            min={command.min}
            max={command.max}
            value={count}
            onChange={(e) => setCount(Math.min(command.max, Math.max(command.min, Number(e.target.value) || command.min)))}
          />
        )}
        <button type="submit" className={chat.send}>{w.send}</button>
      </form>
    </>
  );
}

function CooldownScene({code, w}: SceneProps) {
  const command = readCooldown(code);
  const [until, setUntil] = useState(0);
  const [answers, setAnswers] = useState<string[]>([]);
  const send = () => {
    const now = Date.now();
    const left = Math.ceil((until - now) / 1000);
    if (left <= 0) setUntil(now + command.seconds * 1000);
    setAnswers((old) => [...old, left > 0 ? `${w.wait}${left}${w.secondsLeft}` : command.reply].slice(-3));
  };
  return (
    <>
      <ol className={chat.log} aria-live="polite">
        {answers.map((answer, i) => <Message key={i} used={`/${command.command}`}><div>{answer}</div></Message>)}
      </ol>
      <div className={chat.composer}>
        <span className={chat.typed}>/{command.command}</span>
        <button type="button" className={chat.send} onClick={send}>{w.send}</button>
      </div>
    </>
  );
}

function EmbedScene({code, w}: SceneProps) {
  const card = readEmbed(code);
  return (
    <>
      <ol className={chat.log} aria-live="polite">
        <Message used={`/${card.command}`}>
          <div style={{borderLeft: `4px solid ${card.color}`, borderRadius: 4}}>
            <Embed title={card.title} fields={card.fields} />
          </div>
        </Message>
      </ol>
      <div className={chat.composer}>
        <span className={chat.typed}>/{card.command}</span>
        <button type="button" className={chat.send}>{w.send}</button>
      </div>
    </>
  );
}

const codes = (k: boolean) => ({
  choices: `@Command("order", "${k ? '음료 주문' : 'Order a drink'}")
fun order(
    @Choices("latte", "tea", "juice") kind: String,
    @Range(min = 1, max = 5) cups: Int = 1,
) = "☕ $kind x $cups"`,
  cooldown: `@Cooldown(10)
@Command("daily", "${k ? '보상 받기' : 'Collect a reward'}")
fun daily() = "${k ? '🪙 100코인을 받았어요.' : '🪙 You got 100 coins.'}"`,
  embed: `@Command("status", "${k ? '봇 상태' : 'How the bot is doing'}")
fun status() = embed {
    title = "${k ? '상태' : 'Status'}"
    color = 0x9BD33F
    field("${k ? '서버' : 'Servers'}", "12", inline = true)
    field("${k ? '지연' : 'Ping'}", "38ms", inline = true)
}`,
  confirm: `@Command("wipe", "${k ? '전부 지우기' : 'Delete everything'}")
@Confirm("${k ? '정말 전부 지울까요?' : 'Really delete everything?'}", yes = "${k ? '삭제' : 'Delete'}", no = "${k ? '취소' : 'Cancel'}")
fun wipe() = "${k ? '지웠습니다.' : 'Gone.'}"`,
  counter: `@Command("counter", "${k ? '같이 올리는 숫자' : 'A number to raise'}")
fun counter() = view(store.getLong("counter"))

@Button("add")
suspend fun add(context: ComponentContext) {
    context.updateOrReply(view(store.increment("counter", 1)))
}

private fun view(count: Long) = message {
    content = "${k ? '$count 번 눌렸어요.' : 'Pressed $count times.'}"
    row { button("add", "+1") }
}`,
  forms: `enum class Reason { SPAM, ABUSE, OTHER }

data class Report(
    @Placeholder("${k ? '제목을 입력해 주세요' : 'Give it a title'}") val title: String,
    @Field("${k ? '내용' : 'Details'}", long = true) val detail: String?,
    @Default("{name}") val writer: String,
    val reason: Reason = Reason.OTHER,
)

@Command("report", "${k ? '신고합니다' : 'Report something'}")
suspend fun report(context: CommandContext) {
    val report = context.form<Report>("${k ? '신고' : 'Report'}") ?: return
    context.reply {
        embed {
            title = "\${report.title}"
            field("${k ? '이유' : 'Reason'}", "\${report.reason}")
            field("${k ? '작성자' : 'From'}", "\${report.writer}")
        }
        ephemeral = true
    }
}`,
  pickers: `data class Punish(
    val target: User,
    val role: Role?,
    @Placeholder("${k ? '이유를 적어 주세요' : 'Say why'}") val why: String,
)

@Command("punish", "${k ? '제재합니다' : 'Punish a member'}")
suspend fun punish(context: CommandContext) {
    val punish = context.form<Punish>("${k ? '제재' : 'Punish'}") ?: return
    context.reply("\${punish.target.username}: \${punish.why}")
}`,
  panels: `@Panel("status", every = "1m")
fun status() = embed {
    title = "${k ? '현황' : 'Status'}"
    field("${k ? '서버' : 'Servers'}", "\${bot.guildCount}", inline = true)
}

@Command("board", "${k ? '현황판을 여기에' : 'Put the status panel here'}")
suspend fun board(context: CommandContext) {
    panels.show("status", context.channelId!!)
}`,
  buttons: `@Command("poll", "${k ? '투표를 엽니다' : 'Start a poll'}")
fun poll() = message {
    content = "${k ? '오늘 저녁은 피자?' : 'Pizza tonight?'}"
    row {
        button("yes", "${k ? '좋아' : 'Yes'}", ButtonStyle.SUCCESS)
        button("no", "${k ? '싫어' : 'No'}", ButtonStyle.DANGER)
    }
}

@Button("yes")
fun yes(context: ComponentContext) = "\${context.user.displayName}${k ? '님 참석' : ' is in'}"

@Button("no")
fun no(context: ComponentContext) = "\${context.user.displayName}${k ? '님 불참' : ' is out'}"`,
  tasks: `@Command("remind", "${k ? '나중에 알려주기' : 'Remind me later'}")
fun remind(context: CommandContext, hours: Int, text: String): String {
    tasks.after(hours.hours, ::deliver, context.user.id, text)
    return "${k ? '${hours}시간 뒤에 알려 드릴게요.' : "I'll remind you in $hours hour."}"
}

@Task
suspend fun deliver(userId: String, text: String) {
    client.directMessage(userId, "⏰ $text")
}`,
});

const examples = [
  {id: 'forms', doc: 'components#forms', file: 'Reports.kt', Scene: FormScene, read: (c: string, k: boolean, w: Words) => readForm(c, k, userOf(w))},
  {id: 'pickers', doc: 'components#forms', file: 'Moderation.kt', Scene: FormScene, read: (c: string, k: boolean, w: Words) => readForm(c, k, userOf(w))},
  {id: 'panels', doc: 'panels', file: 'Board.kt', Scene: PanelScene, read: readPanel},
  {id: 'buttons', doc: 'components', file: 'Poll.kt', Scene: PollScene, read: readPoll},
  {id: 'tasks', doc: 'scheduling', file: 'Reminders.kt', Scene: ReminderScene, read: readReminder},
  {id: 'confirm', doc: 'guards', file: 'Wipe.kt', Scene: ConfirmScene, read: readConfirm},
  {id: 'counter', doc: 'store', file: 'Counter.kt', Scene: CounterScene, read: readCounter},
  {id: 'choices', doc: 'commands', file: 'Orders.kt', Scene: ChoicesScene, read: readChoices},
  {id: 'cooldown', doc: 'guards', file: 'Daily.kt', Scene: CooldownScene, read: readCooldown},
  {id: 'embed', doc: 'messages', file: 'Status.kt', Scene: EmbedScene, read: readEmbed},
] as const;

function Example({example, w, korean, hidden}: {example: (typeof examples)[number]; w: Words; korean: boolean; hidden: boolean}) {
  const original = codes(korean)[example.id];
  const [code, setCode] = useState(original);
  // What the chat shows: the code as it was last run, and a counter so that each run starts over.
  const [ran, setRan] = useState({code: original, times: 0});
  const [problem, setProblem] = useState('');
  const [title, text] = w.sections[example.id];

  const run = (next: string) => {
    try {
      example.read(next, korean, w);
      setProblem('');
      setRan((old) => ({code: next, times: old.times + 1}));
    } catch (error) {
      if (!(error instanceof Problem)) throw error;
      setProblem(w.problems[error.key as keyof Words['problems']] + error.detail);
    }
  };

  return (
    <section className={styles.pair} role="tabpanel" aria-label={title} hidden={hidden}>
      <div className={styles.code}>
        <div className={styles.bar}>
          <span>{example.file}</span>
          <button type="button" className={styles.reset} onClick={() => { setCode(original); run(original); }}>
            {w.reset}
          </button>
          <button type="button" className={styles.run} onClick={() => run(code)}>▶ {w.run}</button>
        </div>
        <p className={styles.about}>
          {text} <Link to={`/docs/${example.doc}`}>{w.guide}</Link>
        </p>
        <div className={styles.scroll}>
          <Editor code={code} label={`${w.edit}: ${example.file}`} onChange={setCode} onRun={() => run(code)} />
        </div>
        {problem && <p className={styles.problem} role="alert">{problem}</p>}
      </div>
      <div className={styles.chat}>
        <div className={chat.channel}># general</div>
        <example.Scene key={ran.times} code={ran.code} w={w} korean={korean} />
      </div>
    </section>
  );
}

export default function Examples(): ReactNode {
  const korean = useDocusaurusContext().i18n.currentLocale === 'ko';
  const w = words(korean);
  const [current, setCurrent] = useState<string>(examples[0].id);

  // A link such as /examples#buttons opens that one.
  useEffect(() => {
    const wanted = window.location.hash.slice(1);
    if (examples.some((example) => example.id === wanted)) setCurrent(wanted);
  }, []);

  const pick = (id: string) => {
    setCurrent(id);
    window.history.replaceState(window.history.state, '', `#${id}`);
  };

  return (
    <Layout title={w.title} description={w.lead}>
      <main className={`container ${styles.page}`}>
        <h1>{w.title}</h1>
        <p className={styles.lead}>{w.lead}</p>
        <p className={styles.small}>{w.note}</p>
        <div className={styles.panel}>
          <div className={styles.picker} role="tablist">
            {examples.map((example) => (
              <button
                key={example.id}
                type="button"
                role="tab"
                aria-selected={current === example.id}
                className={styles.pick}
                onClick={() => pick(example.id)}>
                {w.sections[example.id][0].split(':')[0]}
              </button>
            ))}
          </div>
          {/* All stay mounted, so what was typed into one is still there on the way back. */}
          {examples.map((example) => (
            <Example key={example.id} example={example} w={w} korean={korean} hidden={current !== example.id} />
          ))}
        </div>
      </main>
    </Layout>
  );
}
