import { useTranslation } from 'react-i18next';

import type { LifeAreaDto } from '../api';
import { LIFE_AREAS } from '../stores';

/** Chooses a life area; the settings forms use it where the chips of the quick input would be too large. */
export function AreaSelect({
  id,
  value,
  onChange,
}: {
  id: string;
  value: LifeAreaDto;
  onChange: (area: LifeAreaDto) => void;
}) {
  const { t } = useTranslation();
  return (
    <div className="select">
      <select
        id={id}
        value={value}
        onChange={(event) => {
          onChange(event.target.value as LifeAreaDto);
        }}
      >
        {LIFE_AREAS.map((area) => (
          <option key={area} value={area}>
            {t(`lifeArea.${area}`)}
          </option>
        ))}
      </select>
    </div>
  );
}
