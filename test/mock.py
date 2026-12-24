"""Stands in for Alchemy and the sites NFT files live on, using the response format in Alchemy's docs."""
import json,re,http.server,urllib.parse,os,time
B='http://127.0.0.1:9292';A='0x'+'ab'*20
art=lambda n:open('/tmp/art/'+n,'rb').read()
def nft(c,cn,t,name,img=None,anim=None,meta=None,spam=None,thumb=None,**k):
    return {"contract":{"address":c,"name":cn,"openSeaMetadata":{"collectionName":None},"isSpam":spam},"tokenId":t,"tokenType":"ERC721","name":name,"tokenUri":None,
     "image":{"cachedUrl":img,"thumbnailUrl":thumb or img,"pngUrl":None,"contentType":None,"size":None,"originalUrl":img},
     "animation":dict({"cachedUrl":None,"contentType":None,"size":None,"originalUrl":None},**(anim or {})),"raw":{"tokenUri":None,"metadata":meta or {},"error":None},"collection":{"name":cn},"balance":"1"}
c=lambda n:'0x'+f'{n:040x}'
ETH=[nft(c(1),'Live Lines by A. Artist','385000000','Live Lines #0',B+'/a/Study%201.png',meta={"animation_url":B+'/gen/1',"artist":"Ada Quill"}),
 nft(c(1),'Live Lines by A. Artist','385000001','Live Lines #1',B+'/a/Study%202.png',meta={"animation_url":B+'/gen/dead'}),
 nft(c(2),'Moving Things','7','Loop in Blue',B+'/a/Study%203.png',{"cachedUrl":B+'/v','contentType':'video/mp4'},{"animation_url":"ipfs://nothere/x.mp4"}),
 nft(c(3),'Song Covers','1','Track One',B+'/a/Study%204.png',meta={"animation_url":B+'/audio',"created_by":"0x1234567890abcdef","attributes":[{"trait_type":"Artist","value":"DJ Fern"}]}),
 nft(c(4),'On-chain Shapes','9',None,None,meta={"image":"data:image/svg+xml;utf8,<svg xmlns='http://www.w3.org/2000/svg' width='100%' viewBox='0 0 9 9'><rect width='9' height='9' fill='teal'/></svg>"}),
 nft(c(5),'Vague Server','3','Unlabelled',B+'/vague'),nft(c(6),'Lost Art','5','Gone',B+'/gone'),nft(c(8),'Nothing','6','Blank'),
 nft(c(7),'$5000 Claim at free-eth.xyz','1','Visit to claim',B+'/a/Study%201.png')]
# Arbitrum: art whose usual link is small, cropped or missing the fuller file.
ARB=[nft(c(30),'Shrunk','1','Shrunk By Query',B+'/r/tall.png?w=500'),
 nft(c(30),'Shrunk','2','Original On Record',B+'/r/tall.png?crop=1',meta={"image":B+'/r/tall.png?crop=1',"original_image_url":B+'/big/wide.png'}),
 nft(c(30),'Shrunk','3','Bigger At Source',B+'/r/tall.png?crop=1'),
 nft(c(30),'Shrunk','4','Already Best',B+'/big/tall.png'),
 nft(c(31),'Films','1','Small Copy Film',B+'/r/tall.png?crop=1',{"cachedUrl":B+'/film/small.mp4','contentType':'video/mp4'},{"animation_url":B+'/film/large.mp4'}),
 nft(c(32),'Gifs','1','Moving Gif',B+'/big/loop.gif',{"cachedUrl":B+'/big/loop.gif','contentType':'image/gif'},{"animation_url":B+'/big/loop.gif',"image":B+'/big/tall.png'}),
 nft(c(33),'Two Pictures','1','Animation Is A Picture',B+'/big/tall.png',{"cachedUrl":B+'/r/tall.png?crop=1','contentType':'image/png'},{"animation_url":B+'/r/tall.png?crop=1'})]
ARB[2]['image']['originalUrl']=B+'/big/square.png'
BASE=[nft(c(20),'Stamps','%d'%i,'Stamp #%d'%i,B+'/a/Study%%20%d.png'%(i%4+1)) for i in range(150)]
class H(http.server.BaseHTTPRequestHandler):
    def log_message(s,*a):open('/tmp/mock.log','a').write(s.path+'\n')
    def out(s,code,t,b):
        b=b if isinstance(b,bytes) else (b if isinstance(b,str) else json.dumps(b)).encode()
        s.send_response(code);s.send_header('Content-Type',t);s.send_header('Content-Length',str(len(b)));s.send_header('Access-Control-Allow-Origin','*');s.end_headers();s.command=='HEAD' or s.wfile.write(b)
    def do_HEAD(s): s.do_GET()
    def reject(s):
        b=b'{"error":{"message":"Must be authenticated!"}}';s.send_response(401);s.send_header('Content-Length',str(len(b)));s.end_headers();s.wfile.write(b)
    def do_OPTIONS(s):
        s.send_response(204);[s.send_header('Access-Control-Allow-'+k,v) for k,v in(('Origin','*'),('Headers','authorization,content-type'),('Methods','*'))];s.end_headers()
    def do_POST(s):
        d=json.loads(s.rfile.read(int(s.headers['Content-Length'])))
        if not(s.headers.get('Authorization')=='Bearer alch_goodkey123' or 'pathkey123' in s.path): return s.reject()
        p=d['params'][0];J='application/json'
        node='ee6c4522aab0003e8d14cd40a6af439055fd2577951148c14b6cea9a53475835' # vitalik.eth
        ok=node in p['data']
        s.out(200,J,{"result":'0x'+'0'*24+(('cd'*20 if p['data'].startswith('0x0178b8bf') else 'ab'*20) if ok else '0'*40)})
    def do_GET(s):
        u=urllib.parse.urlparse(s.path);q=dict(urllib.parse.parse_qsl(u.query));J='application/json';p=urllib.parse.unquote(u.path)
        if '/nft/v3/' in p:
            net=p.split('/')[1]
            k=s.headers.get('Authorization','')
            if not(k=='Bearer alch_goodkey123' or '/v3/pathkey123/' in p or '/v3/demo/' in p or k=='Bearer demo'): return s.reject()
            if q.get('owner')=='0x000000000000000000000000000000000000dEaD': return s.out(400,J,{"error":{"message":"unable to get all NFTs from burn address, please filter by contract"}})
            if q.get('owner')=='0xd8dA6BF26964aF9D7eEd9e03E53415D37aA96045': return s.out(200,J,{"ownedNfts":[],"totalCount":0,"pageKey":None})
            if net=='shape-mainnet': return s.out(403,J,{"error":{"message":"SHAPE_MAINNET is not enabled for this app"}})
            L={'eth-mainnet':ETH,'base-mainnet':BASE,'arb-mainnet':ARB if os.environ.get('ARB') else []}.get(net,[])
            if 'getNFTMetadata' in p:
                return s.out(200,J,[n for n in L if n['contract']['address']==q['contractAddress'] and n['tokenId']==q['tokenId']][0])
            if q['owner']!=A: L=[]
            k=int(q.get('pageKey','0'));return s.out(200,J,{"ownedNfts":L[k:k+100],"totalCount":len(L),"pageKey":str(k+100) if k+100<len(L) else None})
        if p.startswith('/a/'): return s.out(200,'image/png',art(p[3:]))
        T={'png':'image/png','gif':'image/gif','mp4':'video/mp4'}
        if p.startswith('/big/') or p.startswith('/film/'): return s.out(200,T[p[-3:]],open('/tmp/big/'+p.split('/')[-1],'rb').read())
        if p=='/r/tall.png': return s.out(200,'image/png',open('/tmp/big/'+('crop.png' if q.get('w') or q.get('crop') else 'tall.png'),'rb').read())
        if p=='/v': return s.out(200,'video/mp4',art('Clip ü & 1.mp4'))
        if p=='/vague': return s.out(200,'application/octet-stream',art('loop.gif'))
        if p=='/audio': return s.out(200,'audio/mpeg',b'ID3xxxx')
        if p=='/gen/1': return s.out(200,'text/html','<canvas></canvas>')
        s.out(404,'text/html','<html>no')
http.server.ThreadingHTTPServer(('127.0.0.1',9292),H).serve_forever()
