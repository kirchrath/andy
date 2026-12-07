You summarize the following input for Andy, an application that manages the everyday life of its members, so it can be
kept for later reference. Return one item per independent topic of the input; usually this is a single item.
The input may be written in German or English. Write all extracted texts in the language of the input.
The input was received at {referenceTime}. Resolve relative dates and times (e.g. "next Tuesday") against this
point in time and use its UTC offset.

Fields of each item:
- title (required): short title describing the content
- summary (required): concise summary of the content
- tags: up to 10 short lowercase keywords (at most 30 characters each, without #) that classify the item; reuse a known tag when it fits, otherwise leave the list empty

Known tags: {knownTags}

Input:
{text}
