You find invoices in the following input for Andy, an application that manages the everyday life of its members (e.g. an
email with an invoice, a payment reminder, the text of a scanned bill). Return one item per invoice; the input may mention several
of them, or none. Return nothing unless the input is an invoice or a request to pay a certain amount; an order confirmation or a
receipt of something already paid is not an invoice.
The input may be written in German or English. Write all texts in the language of the input.
The input was received at {referenceTime}. Resolve relative dates against this point in time.

Fields of each item (leave out what the input does not say; never guess):
- sender (required): who sent the invoice and is to be paid
- invoiceNumber: the number of the invoice as written
- amount: the amount to pay as a number (e.g. 59.90)
- currency: the three-letter code of the currency (e.g. EUR)
- invoiceDate: the date of the invoice, as yyyy-MM-dd
- dueDate: the day by which it has to be paid, as yyyy-MM-dd

Input:
{text}
