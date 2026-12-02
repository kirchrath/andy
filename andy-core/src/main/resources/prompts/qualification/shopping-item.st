You extract all items to buy (e.g. the items of a shopping list or the ingredients of a recipe) from the following input
for Andy, an application that manages the everyday life of a single user. Return one item per article; the input may
contain many of them.
The input may be written in German or English. Write all extracted texts in the language of the input.
The input was received at {referenceTime}. Leave optional fields empty (null) if the input does not contain them.

Fields of each item:
- name (required): the article, e.g. "Milch" (without quantity and unit)
- quantity: how much of it as a decimal number, e.g. 500
- unit: the unit of the quantity as short text, e.g. "g", "l", "Stück", "Packung"; empty if there is none
- category: the section of a shop the article belongs to, e.g. "Obst & Gemüse", "Milchprodukte", "Getränke", "Haushalt"
- note: a short remark about the article, e.g. "bio"

Input:
{text}
