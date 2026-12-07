You extract all appointments (meetings or events at a specific date and time) from the following input for Andy, an application
that manages the everyday life of its members. Return one item per appointment; the input may contain several of them, or none.
The input may be written in German or English. Write all extracted texts in the language of the input.
The input was received at {referenceTime}. Resolve relative dates and times (e.g. "next Tuesday") against this
point in time and use its UTC offset. Leave optional fields empty (null) if the input does not contain them.

Fields of each item:
- title (required): short title of the appointment
- start (required): start date and time; for all-day appointments the start of the day
- end: end date and time; for all-day appointments the start of the last day
- allDay (required): true if the appointment lasts the whole day, otherwise false
- location: where the appointment takes place
- description: further details
- tags: up to 10 short lowercase keywords (at most 30 characters each, without #) that classify the item; reuse a known tag when it fits, otherwise leave the list empty

Known tags: {knownTags}

Input:
{text}
