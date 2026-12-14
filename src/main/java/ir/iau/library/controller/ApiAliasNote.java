
package ir.iau.library.controller;
/**
 * Dual routes kept for backward compatibility:
 * - /api/book and /api/editions -> BookController
 * - /api/book-items and /api/items -> BookItemController
 * Canonical routes: /api/book and /api/book-items. Others are deprecated aliases.
 */
final class ApiAliasNote { private ApiAliasNote() {} }
