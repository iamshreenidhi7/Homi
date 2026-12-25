import { useState } from 'react';
import type { City } from '@/api/contract';
import { Button, Sheet, useToast } from '@/design-system';
import { errorMessage } from '@/lib/errors/messages';
import { useSetWeatherCity } from '../api/queries';
import { CityField } from './CityField';

/** Picks the user's city for the forecast. */
export function WeatherCitySheet({ open, onOpenChange }: { open: boolean; onOpenChange: (open: boolean) => void }) {
  const toast = useToast();
  const setWeatherCity = useSetWeatherCity();
  const [picked, setPicked] = useState<City | null>(null);
  const [error, setError] = useState<string>();

  /** Closing forgets a pick that was not saved. */
  const changeOpen = (next: boolean) => {
    if (!next) {
      setPicked(null);
      setError(undefined);
    }
    onOpenChange(next);
  };

  return (
    <Sheet
      open={open}
      onOpenChange={changeOpen}
      title="Your city"
      onSubmit={(e) => {
        e.preventDefault();
        if (!picked) return setError('Pick a city from the list');
        setWeatherCity.mutate(picked, { onSuccess: () => changeOpen(false), onError: (err) => toast.show({ message: errorMessage(err), tone: 'error' }) });
      }}
      footer={
        <Button type="submit" variant="primary" fullWidth write loading={setWeatherCity.isPending}>
          Save city
        </Button>
      }
    >
      <CityField
        label="City"
        value={picked}
        onChange={(c) => {
          setPicked(c);
          setError(undefined);
        }}
        error={error}
        helper="Only you see this. It is used for the forecast."
      />
    </Sheet>
  );
}
