import {usePrismTheme} from '@docusaurus/theme-common';
import {Highlight} from 'prism-react-renderer';
import {type KeyboardEvent, type ReactNode} from 'react';
import styles from './Editor.module.css';

type Props = {code: string; label: string; onChange: (code: string) => void; onRun: () => void};

/** A highlighted code box that can be typed in: the text area lies exactly over the coloured copy. */
export default function Editor({code, label, onChange, onRun}: Props): ReactNode {
  const theme = usePrismTheme();
  const keys = (event: KeyboardEvent<HTMLTextAreaElement>) => {
    if (event.key === 'Enter' && (event.ctrlKey || event.metaKey)) {
      event.preventDefault();
      onRun();
    }
  };
  return (
    <div className={styles.editor}>
      <Highlight theme={theme} code={code} language="kotlin">
        {({tokens, getLineProps, getTokenProps}) => (
          <pre aria-hidden="true">
            {tokens.map((line, i) => (
              <div key={i} {...getLineProps({line})}>
                {line.map((token, key) => <span key={key} {...getTokenProps({token})} />)}
              </div>
            ))}
          </pre>
        )}
      </Highlight>
      <textarea
        value={code}
        aria-label={label}
        spellCheck={false}
        autoCapitalize="off"
        autoCorrect="off"
        onKeyDown={keys}
        onChange={(e) => onChange(e.target.value)}
      />
    </div>
  );
}
