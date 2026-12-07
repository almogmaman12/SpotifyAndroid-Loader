import test from "node:test";
import assert from "node:assert/strict";
import {parseStrictObject} from "./strict-json.mjs";
test("reject duplicate keys, malformed syntax and invalid unicode",()=>{
    assert.deepEqual(parseStrictObject('{"a":1,"b":[true,null,"\\uD83D\\uDE00"]}'),{a:1,b:[true,null,"😀"]});
    for(const raw of ['{"a":1,"a":2}','{"a":1,"\\u0061":2}',"{'a':1}","{a:1}",'{"a":1,}','{"a":1}{}','{"a":01}','{"a":1.0}','{"a":1e0}','{"a":"\\uD800"}','{"a":"\\x41"}','{"a":/*comment*/1}'])
        assert.throws(()=>parseStrictObject(raw));
    assert.throws(()=>parseStrictObject('{"a":'+'['.repeat(40)+'0'+']'.repeat(40)+'}'));
    assert.throws(()=>parseStrictObject('{"a":"😀"}',10));
});
