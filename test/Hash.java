package app.artframe.player;
public class Hash { public static void main(String[] a) throws Exception {
  StringBuilder s=new StringBuilder(); for(byte b:Ens.keccak(new byte[0])) s.append(String.format("%02x",b&255));
  System.out.println("keccak empty "+s.toString().equals("c5d2460186f7233c927e7db2dcc703c0e500b653ca82273b7bfad8045d85a470"));
  System.out.println("node eth "+Ens.node("eth").equals("93cdeb708b7545dc668eb9280176169d1c33cfd8ed6f04690a0bcc88a93fc4ae"));
  System.out.println("node vitalik.eth "+Ens.node("Vitalik.eth").equals("ee6c4522aab0003e8d14cd40a6af439055fd2577951148c14b6cea9a53475835"));
  javax.net.ssl.SSLSocketFactory f=Roots.factory(new java.io.FileInputStream("assets/roots.pem")); System.out.println("roots load "+(f!=null));
}}
