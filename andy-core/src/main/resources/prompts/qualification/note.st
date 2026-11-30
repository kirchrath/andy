You summarize the following input for Andy, an application that manages the everyday life of a single user, so it
can be kept for later reference. Return one item per independent topic of the input; usually this is a single item.
The input may be written in German or English. Write all extracted texts in the language of the input.
The input was received at {referenceTime}. Resolve relative dates and times (e.g. "next Tuesday") against this
point in time and use its UTC offset. Leave optional fields empty (null) if the input does not contain them.

Fields of each item:
- title (required): short title describing the content
- summary (required): concise summary of the content
- tags: up to 5 short lowercase tags (one or two words each, in the language of the input) that make it easy to find the
  note again; prefer these existing tags if they fit: {knownTags}; use a new tag only if none of them fits;
  leave the list empty if no tag fits

Input:
{text}
