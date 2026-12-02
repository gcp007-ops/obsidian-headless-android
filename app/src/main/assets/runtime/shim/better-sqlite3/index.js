'use strict';
// Adaptador: o obsidian-headless usa só pragma/exec/prepare/close; node:sqlite cobre tudo sem módulo nativo.
const { DatabaseSync } = require('node:sqlite');
class Database {
  constructor(path) { this._db = new DatabaseSync(path); }
  get open() { return this._db.isOpen; }
  pragma(source) { return this._db.prepare('PRAGMA ' + source).all(); }
  exec(source) { this._db.exec(source); return this; }
  prepare(source) { return this._db.prepare(source); }
  close() { if (this._db.isOpen) this._db.close(); return this; }
}
module.exports = Database;
module.exports.default = Database;
