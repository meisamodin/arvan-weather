# The Persian «what's new» lines of the current VERSION, taken from index.html's NEWS (for the in-app update sheet)
import re
s = open('index.html', encoding='utf-8').read()
v = re.search(r"const VERSION='([\d.]+)'", s).group(1)
i = s.find("'" + v + "':[", s.find('const NEWS={'))
if i >= 0:
    e = s.find("')]", i)
    print('\n'.join('• ' + x.replace("\\'", "'") for x in re.findall(r"T\('((?:[^'\\]|\\.)*)'", s[i:e + 3])))
