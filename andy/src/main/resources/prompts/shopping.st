You find instructions for the shopping list of a household in the following input for Andy, an application that manages the
everyday life of its members. Return one item per product; the input may mention several of them, or none. Return nothing
unless the input clearly says that something has to be bought or has been bought.
The input may be written in German or English. Write all texts in the language of the input.

Fields of each item:
- text (required): the product, short and without the amount (e.g. "Milch", not "2 Liter Milch"); use the singular or the usual name
- quantity: how many to buy, a whole number of at least 1; use 1 if the input gives no number
- action (required): ADD if the product has to be bought (e.g. "Milch ist alle", "we need bread"), CHECK if it has been bought or is no longer needed (e.g. "Milch gekauft")

Input:
{text}
