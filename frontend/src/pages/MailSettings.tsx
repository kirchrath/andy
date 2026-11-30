import { Trash2 } from 'lucide-react';
import { observer } from 'mobx-react-lite';
import { useState, type SyntheticEvent } from 'react';
import { useTranslation } from 'react-i18next';

import type { LifeAreaDto, MailAccountSettingListItemDto } from '../api';
import { useStores } from '../stores';
import { AreaSelect } from './AreaSelect';

const DEFAULT_PORT = 993;
const DEFAULT_FOLDER = 'INBOX';
const SMALL_ICON_SIZE = 16;
const NAME_PATTERN = /^[A-Za-z0-9_-]{1,50}$/;

/** The IMAP accounts: the list with test and delete, and the form to set one up (or change it by its name). */
export const MailAccountSettings = observer(function MailAccountSettings() {
  const { t } = useTranslation();
  const { settingsStore: store } = useStores();
  const [name, setName] = useState('');
  const [username, setUsername] = useState('');
  const [host, setHost] = useState('');
  const [port, setPort] = useState(String(DEFAULT_PORT));
  const [folder, setFolder] = useState(DEFAULT_FOLDER);
  const [area, setArea] = useState<LifeAreaDto>('PERSONAL');
  const [password, setPassword] = useState('');
  const [invalid, setInvalid] = useState(false);

  const edit = (account: MailAccountSettingListItemDto) => {
    setName(account.name);
    setUsername(account.data.username);
    setHost(account.data.host);
    setPort(String(account.data.port));
    setFolder(account.data.folder);
    setArea(account.data.area);
    setPassword('');
  };

  const save = async (event: SyntheticEvent) => {
    event.preventDefault();
    const portNumber = Number(port);
    const valid =
      NAME_PATTERN.test(name) &&
      username.trim() !== '' &&
      host.trim() !== '' &&
      folder.trim() !== '' &&
      Number.isInteger(portNumber) &&
      portNumber >= 1 &&
      portNumber <= 65535;
    setInvalid(!valid);
    if (!valid) {
      return;
    }
    const saved = await store.saveAccount(
      name,
      { username: username.trim(), host: host.trim(), port: portNumber, folder: folder.trim(), area },
      password,
    );
    if (saved) {
      setName('');
      setUsername('');
      setHost('');
      setPassword('');
    }
  };

  return (
    <section aria-label={t('settings.mail.accounts')}>
      <h3 className="title is-5">{t('settings.mail.accounts')}</h3>
      {store.accounts.length === 0 && <p className="has-text-grey">{t('settings.mail.noAccounts')}</p>}
      <ul className="elements">
        {store.accounts.map((account) => {
          const result = store.testResults[`mail.${account.name}`];
          return (
            <li key={account.name} className="element">
              <div className="element-link">
                <span className="element-body">
                  <span className="element-title">{account.name}</span>
                  <span className="element-summary has-text-grey">
                    {`${account.data.username} · ${account.data.host}:${String(account.data.port)} · ${account.data.folder}`}
                  </span>
                  {!account.passwordSet && (
                    <span className="element-summary has-text-warning">{t('settings.mail.noPassword')}</span>
                  )}
                  {result !== undefined && (
                    <span className={result.ok ? 'has-text-success' : 'has-text-danger'} role="status">
                      {result.ok ? t('settings.testOk') : t('settings.testFailed', { reason: result.message })}
                    </span>
                  )}
                </span>
              </div>
              <div className="buttons">
                <button
                  type="button"
                  className="button is-small"
                  onClick={() => {
                    edit(account);
                  }}
                >
                  {t('settings.mail.edit', { name: account.name })}
                </button>
                <button type="button" className="button is-small" onClick={() => void store.testAccount(account.name)}>
                  {t('settings.mail.test', { name: account.name })}
                </button>
                <button
                  type="button"
                  className="button is-small is-danger is-light"
                  aria-label={t('settings.mail.delete', { name: account.name })}
                  onClick={() => void store.deleteAccount(account.name)}
                >
                  <Trash2 size={SMALL_ICON_SIZE} aria-hidden="true" />
                </button>
              </div>
            </li>
          );
        })}
      </ul>
      <form
        className="box element-form"
        aria-label={t('settings.mail.accountForm')}
        noValidate
        onSubmit={(event) => void save(event)}
      >
        <div className="field">
          <label className="label" htmlFor="mail-name">
            {t('settings.mail.name')}
          </label>
          <input
            id="mail-name"
            className="input"
            value={name}
            onChange={(event) => {
              setName(event.target.value);
            }}
          />
          <p className="help">{t('settings.mail.nameHelp')}</p>
        </div>
        <div className="field">
          <label className="label" htmlFor="mail-username">
            {t('settings.mail.username')}
          </label>
          <input
            id="mail-username"
            className="input"
            value={username}
            onChange={(event) => {
              setUsername(event.target.value);
            }}
          />
        </div>
        <div className="field">
          <label className="label" htmlFor="mail-host">
            {t('settings.mail.host')}
          </label>
          <input
            id="mail-host"
            className="input"
            value={host}
            onChange={(event) => {
              setHost(event.target.value);
            }}
          />
        </div>
        <div className="field">
          <label className="label" htmlFor="mail-port">
            {t('settings.mail.port')}
          </label>
          <input
            id="mail-port"
            className="input"
            inputMode="numeric"
            value={port}
            onChange={(event) => {
              setPort(event.target.value);
            }}
          />
        </div>
        <div className="field">
          <label className="label" htmlFor="mail-folder">
            {t('settings.mail.folder')}
          </label>
          <input
            id="mail-folder"
            className="input"
            value={folder}
            onChange={(event) => {
              setFolder(event.target.value);
            }}
          />
        </div>
        <div className="field">
          <label className="label" htmlFor="mail-area">
            {t('lifeArea.label')}
          </label>
          <AreaSelect id="mail-area" value={area} onChange={setArea} />
        </div>
        <div className="field">
          <label className="label" htmlFor="mail-password">
            {t('settings.mail.password')}
          </label>
          <input
            id="mail-password"
            className="input"
            type="password"
            autoComplete="off"
            value={password}
            onChange={(event) => {
              setPassword(event.target.value);
            }}
          />
          <p className="help">{t('settings.mail.passwordHelp')}</p>
        </div>
        {invalid && (
          <p className="help is-danger" role="alert">
            {t('settings.mail.invalid')}
          </p>
        )}
        <button type="submit" className="button is-primary">
          {t('settings.save')}
        </button>
      </form>
    </section>
  );
});

/** The directories Andy watches for emails (text files, e.g. from the Outlook plugin). */
export const MailDirectorySettings = observer(function MailDirectorySettings() {
  const { t } = useTranslation();
  const { settingsStore: store } = useStores();
  const [name, setName] = useState('');
  const [path, setPath] = useState('');
  const [area, setArea] = useState<LifeAreaDto>('PERSONAL');
  const [invalid, setInvalid] = useState(false);

  const save = async (event: SyntheticEvent) => {
    event.preventDefault();
    const valid = NAME_PATTERN.test(name) && path.trim() !== '';
    setInvalid(!valid);
    if (!valid) {
      return;
    }
    if (await store.saveDirectory(name, { path: path.trim(), area })) {
      setName('');
      setPath('');
    }
  };

  return (
    <section aria-label={t('settings.mail.directories')}>
      <h3 className="title is-5">{t('settings.mail.directories')}</h3>
      <p className="subtitle is-6 has-text-grey">{t('settings.mail.directoriesLead')}</p>
      {store.directories.length === 0 && <p className="has-text-grey">{t('settings.mail.noDirectories')}</p>}
      <ul className="elements">
        {store.directories.map((directory) => (
          <li key={directory.name} className="element">
            <div className="element-link">
              <span className="element-body">
                <span className="element-title">{directory.name}</span>
                <span className="element-summary has-text-grey">{directory.data.path}</span>
              </span>
            </div>
            <button
              type="button"
              className="button is-small is-danger is-light"
              aria-label={t('settings.mail.deleteDirectory', { name: directory.name })}
              onClick={() => void store.deleteDirectory(directory.name)}
            >
              <Trash2 size={SMALL_ICON_SIZE} aria-hidden="true" />
            </button>
          </li>
        ))}
      </ul>
      <form
        className="box element-form"
        aria-label={t('settings.mail.directoryForm')}
        noValidate
        onSubmit={(event) => void save(event)}
      >
        <div className="field">
          <label className="label" htmlFor="directory-name">
            {t('settings.mail.name')}
          </label>
          <input
            id="directory-name"
            className="input"
            value={name}
            onChange={(event) => {
              setName(event.target.value);
            }}
          />
        </div>
        <div className="field">
          <label className="label" htmlFor="directory-path">
            {t('settings.mail.path')}
          </label>
          <input
            id="directory-path"
            className="input"
            value={path}
            onChange={(event) => {
              setPath(event.target.value);
            }}
          />
        </div>
        <div className="field">
          <label className="label" htmlFor="directory-area">
            {t('lifeArea.label')}
          </label>
          <AreaSelect id="directory-area" value={area} onChange={setArea} />
        </div>
        {invalid && (
          <p className="help is-danger" role="alert">
            {t('settings.mail.invalid')}
          </p>
        )}
        <button type="submit" className="button is-primary">
          {t('settings.save')}
        </button>
      </form>
    </section>
  );
});
