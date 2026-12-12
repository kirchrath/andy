import { observer } from 'mobx-react-lite';
import { useEffect, useState, type SyntheticEvent } from 'react';
import { useTranslation } from 'react-i18next';
import { Link, useNavigate } from 'react-router';

import { PATHS, tenantPath } from '../paths';
import { useStores } from '../stores';
import { FileSizeField } from './FileSizeField';
import { OllamaField } from './OllamaField';
import { SaveErrorMessage } from './SaveErrorMessage';

export const TenantCreatePage = observer(function TenantCreatePage() {
  const { t } = useTranslation();
  const { tenantCreateStore: store } = useStores();
  const navigate = useNavigate();
  const [name, setName] = useState('');
  const [ownerEmail, setOwnerEmail] = useState('');
  const [maxFileSizeBytes, setMaxFileSizeBytes] = useState('');
  const [ollamaAllowed, setOllamaAllowed] = useState(false);
  const [note, setNote] = useState('');

  useEffect(() => {
    store.reset();
  }, [store]);

  const submit = async (event: SyntheticEvent) => {
    event.preventDefault();
    const id = await store.create({
      name: name.trim(),
      ownerEmail: ownerEmail.trim(),
      ...(maxFileSizeBytes === '' ? {} : { maxFileSizeBytes: Number(maxFileSizeBytes) }),
      ...(ollamaAllowed ? { ollamaAllowed } : {}),
      ...(note.trim() === '' ? {} : { note: note.trim() }),
    });
    if (id !== null) {
      await navigate(tenantPath(id));
    }
  };

  return (
    <section className="form-page">
      <h1 className="title is-4">{t('tenants.create')}</h1>
      <SaveErrorMessage error={store.error} />
      <form onSubmit={(event) => void submit(event)}>
        <div className="field">
          <label className="label" htmlFor="name">
            {t('tenant.name')}
          </label>
          <div className="control">
            <input
              id="name"
              className="input"
              required
              maxLength={100}
              value={name}
              onChange={(event) => {
                setName(event.target.value);
              }}
            />
          </div>
        </div>
        <div className="field">
          <label className="label" htmlFor="ownerEmail">
            {t('tenant.ownerEmail')}
          </label>
          <div className="control">
            <input
              id="ownerEmail"
              className="input"
              type="email"
              required
              maxLength={254}
              value={ownerEmail}
              onChange={(event) => {
                setOwnerEmail(event.target.value);
              }}
            />
          </div>
          <p className="help">{t('tenant.ownerEmailHelp')}</p>
        </div>
        <FileSizeField
          value={maxFileSizeBytes}
          onChange={setMaxFileSizeBytes}
          required={false}
          emptyHelp={t('tenant.maxFileSizeDefault')}
        />
        <OllamaField checked={ollamaAllowed} onChange={setOllamaAllowed} />
        <div className="field">
          <label className="label" htmlFor="note">
            {t('tenant.note')}
          </label>
          <div className="control">
            <textarea
              id="note"
              className="textarea"
              maxLength={2000}
              value={note}
              onChange={(event) => {
                setNote(event.target.value);
              }}
            />
          </div>
        </div>
        <div className="buttons">
          <button type="submit" className="button is-primary" disabled={store.saving}>
            {t('tenants.create')}
          </button>
          <Link to={PATHS.tenants} className="button">
            {t('common.cancel')}
          </Link>
        </div>
      </form>
    </section>
  );
});
