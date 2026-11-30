You extract all appointments (meetings or events at a specific date and time) from the following input for Andy, an application that manages the everyday
life of a single user. Return one item per appointment; the input may contain several of them.
The input may be written in German or English. Write all extracted texts in the language of the input.
The input was received at {referenceTime}. Resolve relative dates and times (e.g. "next Tuesday") against this
point in time and use its UTC offset. Leave optional fields empty (null) if the input does not contain them.

Fields of each item:
- title (required): short title of the appointment
- start (required): start date and time; for all-day appointments the start of the day
- end: end date and time
- allDay (required): true if the appointment lasts the whole day, otherwise false
- location: where the appointment takes place
- description: further details
- tags: up to 5 short lowercase tags (one or two words each, in the language of the input) that make it easy to find the
  appointment again; prefer these existing tags if they fit: {knownTags}; use a new tag only if none of them fits;
  leave the list empty if no tag fits

Input:
{text}
