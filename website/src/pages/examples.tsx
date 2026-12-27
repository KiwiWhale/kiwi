import Link from '@docusaurus/Link';
import useBaseUrl from '@docusaurus/useBaseUrl';
import useDocusaurusContext from '@docusaurus/useDocusaurusContext';
import CodeBlock from '@theme/CodeBlock';
import Layout from '@theme/Layout';
import {type FormEvent, type ReactNode, useState} from 'react';
import chat from '../components/Demo.module.css';
import styles from './examples.module.css';

function words(korean: boolean) {
  return korean
    ? {
        title: '예제',
        lead: '2.0의 새 기능입니다. 오른쪽 채팅을 직접 눌러 보세요.',
        guide: '문서 보기',
        you: '나',
        send: '보내기',
        submit: '제출',
        cancel: '취소',
        privately: '나에게만 보입니다',
        edited: '(수정됨)',
        formTitle: '폼: 클래스가 곧 모달',
        formText: 'data class의 프로퍼티가 입력 칸이 되고, 채워진 객체로 돌아옵니다.',
        report: '신고',
        subject: '제목',
        detail: '무슨 일인가요',
        reason: '이유',
        reasons: ['Spam', 'Abuse', 'Other'],
        example: '광고가 계속 올라와요',
        received: (title: string, reason: string) => `접수했습니다: ${title} (${reason})`,
        panelTitle: '패널: 스스로 갱신되는 메시지',
        panelText: '한 번 올리면 같은 메시지를 계속 고칩니다. 내용이 바뀔 때만 Discord를 호출합니다.',
        status: 'Status',
        servers: 'Servers',
        join: '새 서버에 초대',
        taskTitle: '예약 작업: 재시작해도 유지',
        taskText: '나중에 할 일을 예약합니다. 봇을 다시 켜도 남아 있습니다.',
        remindText: '물 마시기',
        will: '1시간 뒤에 알려 드릴게요.',
        restart: '봇 재시작',
        restarted: '봇을 다시 켰습니다. 예약은 그대로입니다.',
        skip: '1시간 뒤로',
      }
    : {
        title: 'Examples',
        lead: 'What is new in 2.0. The chat on the right works, so try it.',
        guide: 'Read the guide',
        you: 'you',
        send: 'Send',
        submit: 'Submit',
        cancel: 'Cancel',
        privately: 'Only you can see this',
        edited: '(edited)',
        formTitle: 'Forms: a class is the modal',
        formText: 'Each property of a data class becomes an input, and you get the object back.',
        report: 'Report',
        subject: 'Title',
        detail: 'What happened',
        reason: 'Reason',
        reasons: ['Spam', 'Abuse', 'Other'],
        example: 'Someone keeps posting ads',
        received: (title: string, reason: string) => `Got ${title} (${reason})`,
        panelTitle: 'Panels: a message that stays current',
        panelText: 'Posted once, then edited in place. Discord is only called when something changed.',
        status: 'Status',
        servers: 'Servers',
        join: 'Add to a server',
        taskTitle: 'Tasks: later, even after a restart',
        taskText: 'Schedule work for later. It is still there when the bot comes back.',
        remindText: 'Drink water',
        will: "I'll remind you in 1 hour.",
        restart: 'Restart the bot',
        restarted: 'The bot is back. The reminder is still waiting.',
        skip: 'Skip 1 hour',
      };
}

type Words = ReturnType<typeof words>;

function Message({you, name, used, children}: {you?: boolean; name?: string; used?: string; children: ReactNode}) {
  const logo = useBaseUrl('img/logo.svg');
  return (
    <li className={chat.message}>
      {you ? <span className={chat.avatar} aria-hidden="true" /> : <img className={chat.avatar} src={logo} alt="" />}
      <div>
        <div className={chat.author}>
          <strong>{you ? name : 'kiwi'}</strong>
          {!you && <span className={chat.botTag}>bot</span>}
          {used && <span className={chat.used}>{used}</span>}
        </div>
        {children}
      </div>
    </li>
  );
}

function FormScene({w}: {w: Words}) {
  const [open, setOpen] = useState(true);
  const [title, setTitle] = useState('');
  const [reason, setReason] = useState(0);
  const [answer, setAnswer] = useState('');

  const submit = (event: FormEvent) => {
    event.preventDefault();
    setAnswer(w.received(title.trim() || w.example, w.reasons[reason]));
    setOpen(false);
  };

  return (
    <>
      <ol className={chat.log} aria-live="polite">
        {answer && (
          <Message used="/report">
            <div>{answer}</div>
            <div className={chat.private}>{w.privately}</div>
          </Message>
        )}
      </ol>
      {open && (
        <form className={chat.modal} onSubmit={submit}>
          <strong>{w.report}</strong>
          <label>
            {w.subject}
            <input value={title} maxLength={60} placeholder={w.example} onChange={(e) => setTitle(e.target.value)} />
          </label>
          <label>
            {w.detail}
            <textarea className={styles.area} rows={2} maxLength={200} />
          </label>
          <fieldset className={styles.radios}>
            <legend>{w.reason}</legend>
            {w.reasons.map((label, index) => (
              <label key={label}>
                <input type="radio" name="reason" checked={reason === index} onChange={() => setReason(index)} />
                {label}
              </label>
            ))}
          </fieldset>
          <button type="submit" className={chat.send}>{w.submit}</button>
        </form>
      )}
      <form
        className={chat.composer}
        onSubmit={(event) => {
          event.preventDefault();
          setTitle('');
          setOpen(true);
        }}>
        <span className={chat.typed}>/report</span>
        <button type="submit" className={chat.send}>{w.send}</button>
      </form>
    </>
  );
}

function PanelScene({w}: {w: Words}) {
  const [servers, setServers] = useState(1);
  return (
    <>
      <ol className={chat.log} aria-live="polite">
        <Message used={servers > 1 ? w.edited : undefined}>
          <div className={styles.embed}>
            <strong>{w.status}</strong>
            <span>{w.servers}</span>
            <b>{servers}</b>
          </div>
        </Message>
      </ol>
      <div className={chat.composer}>
        <span className={chat.typed}>@Panel("status")</span>
        <button type="button" className={chat.send} onClick={() => setServers((old) => old + 1)}>{w.join}</button>
      </div>
    </>
  );
}

function TaskScene({w}: {w: Words}) {
  const [state, setState] = useState<'asked' | 'restarted' | 'done'>('asked');
  return (
    <>
      <ol className={chat.log} aria-live="polite">
        <Message used={`/remind hours: 1 text: ${w.remindText}`}>
          <div>{w.will}</div>
        </Message>
        {state === 'restarted' && <li className={styles.notice}>{w.restarted}</li>}
        {state === 'done' && (
          <Message used="DM">
            <div>{w.remindText}</div>
          </Message>
        )}
      </ol>
      <div className={chat.composer}>
        {state === 'done' ? (
          <button type="button" className={chat.send} onClick={() => setState('asked')}>/remind</button>
        ) : (
          <>
            <button type="button" className={styles.quiet} onClick={() => setState('restarted')}>{w.restart}</button>
            <button type="button" className={chat.send} onClick={() => setState('done')}>{w.skip}</button>
          </>
        )}
      </div>
    </>
  );
}

const codes = (korean: boolean) => ({
  form: `enum class Reason { SPAM, ABUSE, OTHER }

data class Report(
    val title: String,
    @Field("${korean ? '무슨 일인가요' : 'What happened'}", long = true) val detail: String?,
    val reason: Reason = Reason.OTHER,
)

@Command("report", "${korean ? '신고합니다' : 'Report something'}")
suspend fun report(context: CommandContext) {
    val report = context.form<Report>("${korean ? '신고' : 'Report'}") ?: return
    context.reply("${korean ? '접수했습니다' : 'Got'} \${report.title}", ephemeral = true)
}`,
  panel: `@Panel("status", every = "1m")
fun status() = embed {
    title = "Status"
    field("Servers", "\${bot.guildCount}", inline = true)
}

@Command("board", "${korean ? '현황판을 여기에' : 'Put the status panel here'}")
suspend fun board(context: CommandContext) {
    panels.show("status", context.channelId!!)
}`,
  task: `@Command("remind", "${korean ? '나중에 알려주기' : 'Remind me later'}")
fun remind(context: CommandContext, hours: Int, text: String): String {
    tasks.after(hours.hours, ::deliver, context.user.id, text)
    return "${korean ? '$hours시간 뒤에 알려 드릴게요.' : "I'll remind you in $hours hour."}"
}

@Task
suspend fun deliver(userId: String, text: String) {
    client.directMessage(userId, text)
}`,
});

export default function Examples(): ReactNode {
  const korean = useDocusaurusContext().i18n.currentLocale === 'ko';
  const w = words(korean);
  const code = codes(korean);
  const sections = [
    {id: 'forms', title: w.formTitle, text: w.formText, file: 'Reports.kt', code: code.form, scene: <FormScene w={w} />},
    {id: 'panels', title: w.panelTitle, text: w.panelText, file: 'Board.kt', code: code.panel, scene: <PanelScene w={w} />},
    {id: 'scheduling', title: w.taskTitle, text: w.taskText, file: 'Reminders.kt', code: code.task, scene: <TaskScene w={w} />},
  ];

  return (
    <Layout title={w.title} description={w.lead}>
      <main className={`container ${styles.page}`}>
        <h1>{w.title}</h1>
        <p className={styles.lead}>{w.lead}</p>
        {sections.map((section) => (
          <section key={section.id} id={section.id} className={styles.section}>
            <h2>{section.title}</h2>
            <p>
              {section.text} <Link to={`/docs/${section.id}`}>{w.guide}</Link>
            </p>
            <div className={styles.pair}>
              <div className={styles.code}>
                <CodeBlock language="kotlin" title={section.file}>{section.code}</CodeBlock>
              </div>
              <div className={styles.chat}>
                <div className={chat.channel}># general</div>
                {section.scene}
              </div>
            </div>
          </section>
        ))}
      </main>
    </Layout>
  );
}
