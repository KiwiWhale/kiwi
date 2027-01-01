import type {SidebarsConfig} from '@docusaurus/plugin-content-docs';

const category = (label: string, items: string[], collapsed = true) => ({
  type: 'category' as const,
  label,
  collapsed,
  items,
});

const sidebars: SidebarsConfig = {
  docs: [
    category('Start here', ['intro', 'getting-started', 'concepts', 'configuration'], false),
    category('Commands and buttons', ['commands', 'components', 'forms', 'interactive', 'text-commands'], false),
    category('Replies and messages', ['messages', 'emojis', 'panels', 'translations', 'variables']),
    category('Rules and errors', ['guards', 'errors']),
    category('Events and server', ['events', 'actions', 'objects', 'forum', 'cache', 'search']),
    category('Saving data', ['store', 'settings', 'dashboard', 'exposed', 'database']),
    category('Voice and music', ['voice', 'music', 'workers']),
    category('Code and background work', ['coroutines', 'application', 'scheduling', 'plugins']),
    category('Test and run', ['testing', 'devtools', 'intellij', 'scaling', 'troubleshooting']),
    category('Reference', ['annotations', 'from-jda', 'upgrading', 'limitations', 'why', 'philosophy']),
  ],
};

export default sidebars;
