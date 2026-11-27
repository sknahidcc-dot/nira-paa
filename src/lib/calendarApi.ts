export interface CalendarEvent {
  id: string;
  summary: string;
  description?: string;
  location?: string;
  start: string;
  end: string;
}

export interface PendingCalendarAction {
  type: 'CREATE' | 'DELETE';
  summary: string;
  startIso?: string;
  endIso?: string;
  description?: string;
  eventId?: string;
}

export async function listUpcomingCalendarEvents(
  accessToken: string
): Promise<CalendarEvent[]> {
  const params = new URLSearchParams({
    singleEvents: 'true',
    orderBy: 'startTime',
    maxResults: '15',
    timeMin: new Date().toISOString(),
  });
  const res = await fetch(
    `https://www.googleapis.com/calendar/v3/calendars/primary/events?${params.toString()}`,
    {
      headers: { Authorization: `Bearer ${accessToken}` },
    }
  );
  if (!res.ok) {
    throw new Error(`Calendar API error: ${res.status}`);
  }
  const data = (await res.json()) as {
    items?: Array<{
      id?: string;
      summary?: string;
      description?: string;
      location?: string;
      start?: { dateTime?: string; date?: string };
      end?: { dateTime?: string; date?: string };
    }>;
  };
  return (data.items || []).map((item) => ({
    id: item.id || '',
    summary: item.summary || '(শিরোনামহীন)',
    description: item.description,
    location: item.location,
    start: item.start?.dateTime || item.start?.date || '',
    end: item.end?.dateTime || item.end?.date || '',
  }));
}

export async function createCalendarEvent(
  accessToken: string,
  payload: {
    summary: string;
    startIso: string;
    endIso: string;
    description?: string;
  }
): Promise<CalendarEvent> {
  const res = await fetch(
    'https://www.googleapis.com/calendar/v3/calendars/primary/events',
    {
      method: 'POST',
      headers: {
        Authorization: `Bearer ${accessToken}`,
        'Content-Type': 'application/json',
      },
      body: JSON.stringify({
        summary: payload.summary,
        description: payload.description || undefined,
        start: { dateTime: payload.startIso },
        end: { dateTime: payload.endIso },
      }),
    }
  );
  if (!res.ok) {
    const errText = await res.text();
    throw new Error(`ইভেন্ট তৈরি করা যায়নি (${res.status}): ${errText}`);
  }
  const created = (await res.json()) as {
    id?: string;
    summary?: string;
    start?: { dateTime?: string; date?: string };
    end?: { dateTime?: string; date?: string };
  };
  return {
    id: created.id || '',
    summary: created.summary || payload.summary,
    start: created.start?.dateTime || payload.startIso,
    end: created.end?.dateTime || payload.endIso,
  };
}

export async function deleteCalendarEvent(
  accessToken: string,
  eventId: string
): Promise<void> {
  const res = await fetch(
    `https://www.googleapis.com/calendar/v3/calendars/primary/events/${encodeURIComponent(eventId)}`,
    {
      method: 'DELETE',
      headers: { Authorization: `Bearer ${accessToken}` },
    }
  );
  if (!res.ok) {
    throw new Error(`ইভেন্ট মুছা যায়নি (${res.status})`);
  }
}
