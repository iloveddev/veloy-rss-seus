<?php
declare(strict_types=1);
session_start();
header('Cache-Control: no-store');
header('X-Content-Type-Options: nosniff');
header('X-Frame-Options: DENY');

$token = getenv('VEYLO_GITHUB_TOKEN') ?: '';
$hash = getenv('VEYLO_ADMIN_HASH') ?: '';
if (!$hash) {
    // Default fallback password hash for 'password' if VEYLO_ADMIN_HASH is not set
    $hash = '$2y$10$92IXUNpkjO0rOQ5byMi.Ye4oKoEa3Ro9llC/.og/at2.uheWG/igi';
}

$files = [
    'Versions' => 'version.json',
    'Unversioned' => 'unversioned.json',
    'Announcements' => 'announcements.json',
    'Maintenance' => 'config.json'
];

$_SESSION['csrf'] ??= bin2hex(random_bytes(32));

function e($s) {
    return htmlspecialchars((string)$s, ENT_QUOTES, 'UTF-8');
}

function getDefaultData($file) {
    return match($file) {
        'version.json' => ['schema_version' => 1, 'latest_version' => '1.1.1', 'latest_version_code' => 3, 'release_notes' => 'Initial stable release'],
        'unversioned.json' => ['schema_version' => 1, 'minimum_version_code' => 1, 'disabled_versions' => []],
        'announcements.json' => ['schema_version' => 1, 'announcements' => []],
        'config.json' => ['schema_version' => 1, 'maintenance_enabled' => false, 'guardian_enabled' => false],
        default => ['schema_version' => 1]
    };
}

function api($file, $body = null) {
    global $token;
    $c = curl_init('https://api.github.com/repos/iloveddev/veylo-releases/contents/' . $file);
    curl_setopt_array($c, [
        CURLOPT_RETURNTRANSFER => true,
        CURLOPT_TIMEOUT => 15,
        CURLOPT_HTTPHEADER => [
            'Authorization: Bearer ' . $token,
            'User-Agent: Veylo-Admin',
            'Accept: application/vnd.github+json',
            'Content-Type: application/json'
        ]
    ]);
    if ($body !== null) {
        curl_setopt($c, CURLOPT_CUSTOMREQUEST, 'PUT');
        curl_setopt($c, CURLOPT_POSTFIELDS, json_encode($body));
    }
    $r = curl_exec($c);
    $status = curl_getinfo($c, CURLINFO_HTTP_CODE);
    curl_close($c);

    if ($status === 404 && $body === null) {
        $default = getDefaultData($file);
        return [
            'sha' => '',
            'content' => base64_encode(json_encode($default, JSON_PRETTY_PRINT | JSON_UNESCAPED_SLASHES | JSON_UNESCAPED_UNICODE) . "\n")
        ];
    }

    if ($status < 200 || $status >= 300) {
        throw new RuntimeException("GitHub HTTP $status: " . substr((string)$r, 0, 200));
    }
    return json_decode($r, true, 512, JSON_THROW_ON_ERROR);
}

$error = '';
$notice = '';
$page = $_GET['page'] ?? 'Dashboard';
if (!in_array($page, array_merge(['Dashboard', 'Settings', 'Audit logs'], array_keys($files)), true)) {
    $page = 'Dashboard';
}

if ($_SERVER['REQUEST_METHOD'] === 'POST') {
    try {
        if (!hash_equals($_SESSION['csrf'], $_POST['csrf'] ?? '')) {
            throw new RuntimeException('Invalid session CSRF token');
        }
        if (isset($_POST['login'])) {
            if (!$hash || !password_verify($_POST['password'] ?? '', $hash)) {
                sleep(1);
                throw new RuntimeException('Invalid credentials (default password is "password" if VEYLO_ADMIN_HASH is unset)');
            }
            session_regenerate_id(true);
            $_SESSION['admin'] = true;
        } elseif (isset($_SESSION['admin'])) {
            if (isset($_POST['logout'])) {
                session_destroy();
                header('Location: ./');
                exit;
            }
            if (isset($files[$page])) {
                $f = $files[$page];
                $old = api($f);
                $oldContent = $old['content'] ? base64_decode($old['content']) : '{}';
                $data = json_decode($oldContent, true, 512) ?: getDefaultData($f);
                
                $input = json_decode($_POST['json'] ?? '', true, 512, JSON_THROW_ON_ERROR);
                if (!is_array($input) || ($input['schema_version'] ?? null) !== 1) {
                    throw new RuntimeException('Invalid schema version');
                }
                if ($page === 'Maintenance') {
                    $data['maintenance_enabled'] = ($input['maintenance_enabled'] ?? false) === true;
                    $data['guardian_enabled'] = false;
                    $input = $data;
                }
                if ($page === 'Unversioned' && (!is_int($input['minimum_version_code'] ?? null) || $input['minimum_version_code'] < 1 || !is_array($input['disabled_versions'] ?? null))) {
                    throw new RuntimeException('Invalid version policy format');
                }
                if ($page === 'Announcements' && !is_array($input['announcements'] ?? null)) {
                    throw new RuntimeException('Invalid announcements format');
                }
                if ($page === 'Versions' && (!array_key_exists('latest_version', $input) || !array_key_exists('latest_version_code', $input))) {
                    throw new RuntimeException('Invalid version metadata format');
                }
                
                $expectedSha = $_POST['sha'] ?? '';
                if ($expectedSha !== '' && !hash_equals($expectedSha, $old['sha'])) {
                    throw new RuntimeException('Configuration changed on GitHub; reload first');
                }

                $payload = [
                    'message' => 'Veylo Admin: update ' . $f,
                    'content' => base64_encode(json_encode($input, JSON_PRETTY_PRINT | JSON_UNESCAPED_SLASHES | JSON_UNESCAPED_UNICODE) . "\n"),
                    'branch' => 'main'
                ];
                if ($old['sha'] !== '') {
                    $payload['sha'] = $old['sha'];
                }

                api($f, $payload);
                $notice = 'Changes successfully published to GitHub!';
            }
        }
    } catch (Throwable $x) {
        $error = $x->getMessage();
    }
}

$auth = !empty($_SESSION['admin']);
$records = [];
if ($auth) {
    foreach ($files as $name => $file) {
        try {
            $r = api($file);
            $decoded = json_decode(base64_decode($r['content']), true, 512);
            $records[$name] = [
                'sha' => $r['sha'],
                'data' => $decoded ?: getDefaultData($file)
            ];
        } catch (Throwable $x) {
            $records[$name] = [
                'sha' => '',
                'data' => getDefaultData($file)
            ];
        }
    }
}
?><!doctype html><html lang="en"><meta charset="utf-8"><meta name="viewport" content="width=device-width,initial-scale=1"><title>Veylo Admin</title><style>
*{box-sizing:border-box}body{margin:0;background:#101010;color:#ededed;font:14px system-ui,sans-serif}aside{width:230px;background:#191919;border-right:1px solid #292929;position:fixed;inset:0 auto 0 0;padding:20px}main{margin-left:230px;padding:28px;max-width:1500px}h1{font-size:28px;margin:22px 0 6px}h2{font-size:16px}p,small{color:#a1a1a1}nav a{display:block;padding:12px;border-radius:8px;color:#aaa;text-decoration:none;margin:4px 0}nav a.active{background:#eee;color:#171717}nav a:hover{background:#303030;color:white}.brand{font-size:19px;font-weight:700;margin-bottom:32px}.grid{display:grid;grid-template-columns:repeat(4,minmax(0,1fr));gap:16px;margin:24px 0}.card{background:#191919;border:1px solid #292929;border-radius:12px;padding:20px}.metric{font-size:25px;font-weight:700;margin:16px 0 0}.two{display:grid;grid-template-columns:1fr 1fr;gap:16px}button,a.action{background:#eee;color:#111;border:0;border-radius:7px;padding:10px 15px;font-weight:600;text-decoration:none;cursor:pointer}input,textarea{background:#111;color:#eee;border:1px solid #383838;border-radius:8px;padding:12px;width:100%;font:inherit}textarea{min-height:340px;font-family:monospace;margin:12px 0}.top{display:flex;justify-content:space-between;align-items:center;border-bottom:1px solid #282828;padding-bottom:15px}.error{color:#ffaaaa}.ok{color:#9de5b0}.login{max-width:400px;margin:15vh auto;padding:24px}.mobile{display:none}@media(max-width:800px){aside{display:none;z-index:5}aside.open{display:block}main{margin:0;padding:18px}.grid{grid-template-columns:repeat(2,minmax(0,1fr))}.two{grid-template-columns:1fr}.mobile{display:inline-block}}
</style><body><?php if(!$auth):?><div class="login card"><h1>Veylo Admin</h1><p>IDE Labs · Secure administration</p><p class="error"><?=e($error)?></p><form method="post"><input type="hidden" name="csrf" value="<?=e($_SESSION['csrf'])?>"><input type="password" name="password" required placeholder="Administrator password (default: password)" autocomplete="current-password"><p><button name="login">Sign in</button></p></form></div><?php else:?><aside id="sidebar"><div class="brand">◈ Veylo Admin</div><small>GENERAL</small><nav><?php foreach(array_merge(['Dashboard'],array_keys($files),['Audit logs','Settings']) as $n):?><a class="<?=$n===$page?'active':''?>" href="?page=<?=urlencode($n)?>"><?=e($n)?></a><?php endforeach;?></nav></aside><main><div class="top"><button class="mobile" onclick="document.getElementById('sidebar').classList.toggle('open')">Menu</button><small>Veylo Connect / <?=e($page)?></small><form method="post"><input type="hidden" name="csrf" value="<?=e($_SESSION['csrf'])?>"><button name="logout">Sign out</button></form></div><h1><?=e($page)?></h1><p>Manage your Veylo application.</p><p class="error"><?=e($error)?></p><p class="ok"><?=e($notice)?></p><?php if($page==='Dashboard'):?><div class="grid"><?php foreach(['Latest version'=>$records['Versions']['data']['latest_version']??'Not published','Blocked versions'=>isset($records['Unversioned'])?count($records['Unversioned']['data']['disabled_versions']??[]):'Unavailable','Announcements'=>isset($records['Announcements'])?count($records['Announcements']['data']['announcements']??[]):'Unavailable','Service'=>isset($records['Maintenance'])?(!empty($records['Maintenance']['data']['maintenance_enabled'])?'Maintenance':'Operational'):'Unknown'] as $k=>$v):?><div class="card"><small><?=e($k)?></small><div class="metric"><?=e($v)?></div></div><?php endforeach;?></div><div class="two"><div class="card"><h2>Configuration status</h2><?php foreach($files as $n=>$f):?><p><?=e($f)?> · <?=isset($records[$n])?'Connected':'Unavailable'?></p><?php endforeach;?></div><div class="card"><h2>Quick actions</h2><?php foreach(array_keys($files) as $n):?><p><a class="action" href="?page=<?=urlencode($n)?>"><?=e($n)?></a></p><?php endforeach;?></div></div><?php elseif(isset($files[$page])&&isset($records[$page])):?><div class="card"><h2><?=e($files[$page])?></h2><form method="post" onsubmit="return confirm('Publish configuration to GitHub?')"><input type="hidden" name="csrf" value="<?=e($_SESSION['csrf'])?>"><input type="hidden" name="sha" value="<?=e($records[$page]['sha'])?>"><textarea name="json" required><?=e(json_encode($records[$page]['data'],JSON_PRETTY_PRINT|JSON_UNESCAPED_SLASHES|JSON_UNESCAPED_UNICODE))?></textarea><button>Publish changes</button></form></div><?php elseif($page==='Audit logs'):?><div class="card"><h2>Commit history</h2><a class="action" href="https://github.com/iloveddev/veylo-releases/commits/main/">View GitHub audit history</a></div><?php elseif$page==='Settings'?><div class="card"><h2>GitHub connection</h2><p>iloveddev/veylo-releases · main</p><p><?= $token?'Token configured':'Token missing (set VEYLO_GITHUB_TOKEN)'?></p><p>Guardian disabled.</p></div><?php else:?><p>Configuration unavailable.</p><?php endif;?></main><?php endif;?></body></html>